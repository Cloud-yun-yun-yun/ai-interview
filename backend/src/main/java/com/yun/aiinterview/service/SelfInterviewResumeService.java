package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yun.aiinterview.entity.SelfInterviewResume;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.SelfInterviewResumeMapper;
import com.yun.aiinterview.pojo.dto.SelfInterviewResumeUpdateDTO;
import com.yun.aiinterview.pojo.vo.SelfInterviewResumeItemVO;
import com.yun.aiinterview.pojo.vo.SelfInterviewResumeVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 自助面试简历服务：上传文件 -> 自动解析为文字 -> 入库；支持列表、查看、编辑文字、删除。
 * 归属身份为用户端模型配置表的 id（由 X-Client-Token 解析得到）。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SelfInterviewResumeService {

    /** 允许上传的简历文件扩展名白名单 */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "md", "markdown", "txt", "html", "htm", "doc", "docx");
    /** 简历正文字符上限 */
    private static final int MAX_TEXT_LENGTH = 20000;

    private final SelfInterviewResumeMapper resumeMapper;
    private final FileService fileService;
    private final UserModelConfigService configService;

    public SelfInterviewResumeVO upload(String token, MultipartFile file) {
        Long clientId = configService.requireClientId(token);
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件为空");
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.lastIndexOf('.') == -1
                || !ALLOWED_EXTENSIONS.contains(extensionOf(originalFilename))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "文件格式不支持，请上传 PDF、Word、Markdown、TXT 或 HTML 格式的简历");
        }

        String fileHash = fileService.calculateHash(file);
        Long existsCount = resumeMapper.selectCount(new LambdaQueryWrapper<SelfInterviewResume>()
                .eq(SelfInterviewResume::getClientId, clientId)
                .eq(SelfInterviewResume::getFileHash, fileHash));
        if (existsCount != null && existsCount > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该简历已上传过，请勿重复上传");
        }

        String text = fileService.parseText(file);
        if (text == null || text.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "未能从文件中提取到文本，可能是扫描件或文件损坏");
        }
        text = text.trim();
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "简历文本过长（" + text.length() + " 字符），请精简后再上传");
        }

        String name = originalFilename.substring(0, originalFilename.lastIndexOf('.')).trim();
        if (name.isBlank()) {
            name = originalFilename;
        }
        LocalDateTime now = LocalDateTime.now();
        SelfInterviewResume resume = SelfInterviewResume.builder()
                .clientId(clientId)
                .name(name)
                .content(text)
                .textLength(text.length())
                .fileHash(fileHash)
                .createTime(now)
                .updateTime(now)
                .build();
        resumeMapper.insert(resume);
        log.info("自助面试简历已上传解析：id={}, clientId={}, textLength={}", resume.getId(), clientId, text.length());
        return toVO(resume);
    }

    public List<SelfInterviewResumeItemVO> list(String token) {
        Long clientId = configService.requireClientId(token);
        return resumeMapper.selectList(new LambdaQueryWrapper<SelfInterviewResume>()
                        .eq(SelfInterviewResume::getClientId, clientId)
                        .orderByDesc(SelfInterviewResume::getId))
                .stream()
                .map(r -> new SelfInterviewResumeItemVO(
                        r.getId(), r.getName(), r.getTextLength(), r.getUpdateTime()))
                .toList();
    }

    public SelfInterviewResumeVO get(String token, Long id) {
        Long clientId = configService.requireClientId(token);
        return toVO(findOwned(id, clientId));
    }

    public SelfInterviewResumeVO update(String token, Long id, SelfInterviewResumeUpdateDTO dto) {
        Long clientId = configService.requireClientId(token);
        SelfInterviewResume existing = findOwned(id, clientId);
        if (dto == null || dto.getContent() == null || dto.getContent().trim().isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "简历正文不能为空");
        }
        String content = dto.getContent().trim();
        if (content.length() > MAX_TEXT_LENGTH) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "简历文本过长（" + content.length() + " 字符），上限 " + MAX_TEXT_LENGTH + " 字符");
        }
        String name = dto.getName() == null ? "" : dto.getName().trim();
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<SelfInterviewResume> update = new LambdaUpdateWrapper<SelfInterviewResume>()
                .eq(SelfInterviewResume::getId, existing.getId())
                .eq(SelfInterviewResume::getClientId, clientId)
                .set(SelfInterviewResume::getContent, content)
                .set(SelfInterviewResume::getTextLength, content.length())
                .set(SelfInterviewResume::getUpdateTime, now);
        if (!name.isEmpty()) {
            update.set(SelfInterviewResume::getName, name);
        }
        resumeMapper.update(null, update);
        return toVO(resumeMapper.selectById(existing.getId()));
    }

    public void delete(String token, Long id) {
        Long clientId = configService.requireClientId(token);
        SelfInterviewResume existing = findOwned(id, clientId);
        resumeMapper.deleteById(existing.getId());
    }

    private SelfInterviewResume findOwned(Long id, Long clientId) {
        SelfInterviewResume resume = resumeMapper.selectOne(new LambdaQueryWrapper<SelfInterviewResume>()
                .eq(SelfInterviewResume::getId, id)
                .eq(SelfInterviewResume::getClientId, clientId));
        if (resume == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "简历不存在或无权访问：" + id);
        }
        return resume;
    }

    private SelfInterviewResumeVO toVO(SelfInterviewResume r) {
        return new SelfInterviewResumeVO(
                r.getId(), r.getName(), r.getContent(), r.getTextLength(), r.getUpdateTime());
    }

    private static String extensionOf(String filename) {
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }
}