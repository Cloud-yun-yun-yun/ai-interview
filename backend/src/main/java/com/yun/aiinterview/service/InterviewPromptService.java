package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.CandidateResume;
import com.yun.aiinterview.entity.SelfInterviewResume;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.CandidateResumeMapper;
import com.yun.aiinterview.mapper.SelfInterviewResumeMapper;
import com.yun.aiinterview.pojo.dto.InterviewPromptDTO;
import com.yun.aiinterview.pojo.enums.InterviewDirection;
import com.yun.aiinterview.pojo.vo.InterviewPromptVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 面试提示词编排服务：
 * 1. 提示词文本通过 Spring ResourceLoader 按需加载（用到哪个读哪个）+ 懒缓存，
 *    来源由 PROMPT_LOCATION（考察规则）和 KNOWLEDGE_LOCATION（参考资料）两个前缀决定。
 * 2. 按前端传来的方向 id + 简历 id 编排系统提示词：
 *    通用规则 + 方向考察规则 + 方向参考资料 + 简历正文 + 历史记忆。
 * 简历正文由后端按 id 从库里读取并校验归属，前端不传简历原文。
 */
@Service
@Slf4j
public class InterviewPromptService {

    /** 资源位置前缀：改这里即可切换来源（classpath:jar 内 / file:外部目录热更新） */
    private static final String PROMPT_LOCATION = "classpath:prompts/";
    /** 参考资料目录：按方向存放，backend / frontend / fullstack，缺失的方向跳过 */
    private static final String KNOWLEDGE_LOCATION = "classpath:knowledge/";
    private final SelfInterviewResumeMapper selfResumeMapper;
    private final CandidateResumeMapper candidateResumeMapper;
    private final ResourceLoader resourceLoader;
    private final InterviewMemoryService interviewMemoryService;

    /** 懒缓存：只有第一次用到某个提示词时才从 resource 读取，之后命中内存。Optional.empty 代表读取失败不重复尝试 */
    private final Map<String, Optional<String>> promptCache = new ConcurrentHashMap<>();

    public InterviewPromptService(SelfInterviewResumeMapper selfResumeMapper, CandidateResumeMapper candidateResumeMapper,
                                  ResourceLoader resourceLoader,
                                  InterviewMemoryService interviewMemoryService) {
        this.selfResumeMapper = selfResumeMapper;
        this.candidateResumeMapper = candidateResumeMapper;
        this.resourceLoader = resourceLoader;
        this.interviewMemoryService = interviewMemoryService;
    }

    /**
     * 按需加载单个提示词文件：先查缓存，未命中才用 ResourceLoader 读文件，读到后缓存。
     * 这样启动时不做全量 IO，运行时也不会每场面试重复读磁盘。
     */
    private String prompt(String name) {
        return loadCached(PROMPT_LOCATION, name);
    }

    /** 方向参考资料：knowledge/{directionId}.txt，没有该文件的方向（custom / general）返回空串 */
    private String knowledge(String directionId) {
        return loadCached(KNOWLEDGE_LOCATION, directionId);
    }

    /** 先查缓存，未命中才用 ResourceLoader 读文件；缓存按「目录 + 文件名」隔离，避免 prompts 与 knowledge 同名文件串味 */
    private String loadCached(String location, String name) {
        String key = location + name;
        Optional<String> cached = promptCache.get(key);
        if (cached != null) {
            return cached.orElse("");
        }
        Optional<String> loaded = loadFile(location, name);
        promptCache.put(key, loaded);
        return loaded.orElse("");
    }

    private Optional<String> loadFile(String location, String name) {
        try {
            Resource resource = resourceLoader.getResource(location + name + ".txt");
            try (InputStream in = resource.getInputStream()) {
                String text = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
                log.info("面试提示词按需加载：{}{}", location, name);
                return Optional.of(text);
            }
        } catch (Exception e) {
            log.warn("面试提示词加载失败：{}{}，将使用空文本兜底", location, name, e);
            return Optional.empty();
        }
    }

    /**
     * 编排系统提示词。
     *
     * @return 完整 instructions，供前端作为全模态模型的 system prompt
     */
    public InterviewPromptVO buildInstructions(InterviewPromptDTO dto, Long clientId) {
        InterviewDirection direction = InterviewDirection.fromId(dto.getDirectionId());
        StringBuilder sb = basePrompt(direction, dto.getJdText());

        String resumeName = "";
        Long resumeId = dto.getResumeId();
        if (resumeId != null) {
            SelfInterviewResume resume = selfResumeMapper.selectOne(
                    new LambdaQueryWrapper<SelfInterviewResume>()
                            .eq(SelfInterviewResume::getId, resumeId)
                            .eq(SelfInterviewResume::getClientId, clientId));
            if (resume == null) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "简历不存在或无权访问：" + resumeId);
            }
            resumeName = resume.getName() == null ? "" : resume.getName();
            appendResume(sb, resume.getContent());
        }

        appendMemory(sb, direction, clientId);
        return new InterviewPromptVO(sb.toString(), direction.getLabel(), resumeName);
    }

    /**
     * 企业正式面试的提示词编排：
     * 方向大纲 / 参考资料 / 自定义 JD 与自助面试一致，简历改从管理端上传的「候选人简历」读取；
     * 不注入个人历史记忆 —— 每场正式考试独立出题，不参考同一账号的其他场次。
     */
    public InterviewPromptVO buildEnterpriseInstructions(String directionId, String jdText, Long candidateResumeId) {
        InterviewDirection direction = InterviewDirection.fromId(directionId);
        StringBuilder sb = basePrompt(direction, jdText);

        String resumeName = "";
        if (candidateResumeId != null) {
            CandidateResume resume = candidateResumeMapper.selectById(candidateResumeId);
            if (resume != null) {
                resumeName = resume.getName() == null ? "" : resume.getName();
                appendResume(sb, resume.getContent());
            }
        }
        return new InterviewPromptVO(sb.toString(), direction.getLabel(), resumeName);
    }

    /** 公共骨架：通用规则 + 方向考察规则 + 方向参考资料 + 自定义 JD */
    private StringBuilder basePrompt(InterviewDirection direction, String jdTextRaw) {
        StringBuilder sb = new StringBuilder();
        sb.append(prompt("common")).append("\n\n");

        String outline = prompt(direction.getId());
        if (outline.isBlank()) {
            outline = prompt("general");
        }
        sb.append(outline);

        // 方向参考资料：固定岗位整包注入，作为出题依据；custom / general 没有对应文件，跳过
        String reference = knowledge(direction.getId());
        if (!reference.isBlank()) {
            sb.append("\n\n").append(reference);
        }

        // 自定义 JD：把候选人粘贴的岗位描述追加到提示词，作为本场提问依据
        String jdText = jdTextRaw == null ? "" : jdTextRaw.trim();
        if (direction == InterviewDirection.CUSTOM && !jdText.isEmpty()) {
            sb.append("\n\n【目标岗位 JD】\n").append(jdText);
        }
        return sb;
    }

    /** 追加候选人简历正文（没有正文就什么都不加，避免模型凭空提「简历」） */
    private void appendResume(StringBuilder sb, String content) {
        if (content != null && !content.isBlank()) {
            sb.append("\n\n【候选人简历（仅供你参考，切勿朗读或复述）】\n")
              .append(content.trim());
        }
    }

    /** 自助面试的历史记忆：查当前客户端身份同方向下 AI 问过的完整问题，拼进提示词，避免重复提问 */
    private void appendMemory(StringBuilder sb, InterviewDirection direction, Long clientId) {
        // 读取失败不应影响面试正常开始，故整体 try-catch 兜底。
        try {
            List<String> history = interviewMemoryService.findRecent(direction.getId(), clientId);
            if (!history.isEmpty()) {
                String memoryGuide = prompt("memory");
                if (!memoryGuide.isBlank()) {
                    sb.append("\n\n").append(memoryGuide);
                }
                for (int i = 0; i < history.size(); i++) {
                    sb.append('\n').append(i + 1).append(". ").append(history.get(i));
                }
            }
        } catch (Exception e) {
            log.warn("拼接历史面试记忆失败，本次面试将不带记忆：{}", e.getMessage());
        }
    }
}