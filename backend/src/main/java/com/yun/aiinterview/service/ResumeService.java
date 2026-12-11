package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import com.yun.aiinterview.entity.Resume;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.ResumeMapper;
import com.yun.aiinterview.pojo.vo.AsyncTaskStatus;
import com.yun.aiinterview.pojo.vo.ResumeVO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.yun.aiinterview.entity.Resume.ACCEPT_INTERVIEW;

/**
 * 简历服务：轻量化，只负责上传解析、列表与删除。
 * 简历分析已移除，相关异步分析队列一并删除。
 */
@Service
@Slf4j
public class ResumeService extends ServiceImpl<ResumeMapper, Resume> {

    /** 允许上传的简历文件扩展名白名单 */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "md", "markdown", "txt", "html", "htm", "doc", "docx");

    private final FileService fileService;
    private final ResumeMapper resumeMapper;

    public ResumeService(FileService fileService, ResumeMapper resumeMapper) {
        this.fileService = fileService;
        this.resumeMapper = resumeMapper;
    }

    public void uploadAndParse(Long userId, MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文件为空");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null
                || originalFilename.lastIndexOf('.') == -1
                || !ALLOWED_EXTENSIONS.contains(extensionOf(originalFilename))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "文件格式不支持，请上传 PDF、Word、Markdown、TXT 或 HTML 格式的简历");
        }

        String fileHash = fileService.calculateHash(file);
        Long existsCount = resumeMapper.selectCount(
                new LambdaQueryWrapper<Resume>()
                        .eq(Resume::getFileHash, fileHash)
                        .eq(Resume::getUserId, userId));
        if (existsCount != null && existsCount > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该简历已上传过，请勿重复上传");
        }

        String name = originalFilename.substring(0, originalFilename.lastIndexOf('.'));
        if (name.isBlank()) {
            name = originalFilename;
        }

        String text = fileService.parseText(file);
        if (text == null || text.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "未能从文件中提取到文本，可能是扫描件或文件损坏");
        }
        int len = text.length();
        if (len > Resume.MAX_TEXT_LENGTH) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "文本过长（" + len + " 字符），超过单页上限");
        }
        Resume resume = Resume.builder()
                .userId(userId)
                .content(text)
                .textLength(len)
                .asyncTaskStatus(AsyncTaskStatus.COMPLETED)
                .name(name)
                .fileHash(fileHash)
                .interviewStatus(ACCEPT_INTERVIEW)
                .build();
        resumeMapper.insert(resume);
        log.info("简历上传+解析完成，文本长度={}", len);
    }

    /** 提取文件扩展名（小写，不含点） */
    private static String extensionOf(String filename) {
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }

    @Transactional
    public void deleteResume(Long resumeId, Long userId) {
        Resume resume = resumeMapper.selectById(resumeId);
        if (resume == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "简历不存在：" + resumeId);
        }
        if (!resume.getUserId().equals(userId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权删除他人的简历");
        }
        resumeMapper.deleteById(resumeId);
    }

    public List<ResumeVO> listResumes(Long userId) {
        return resumeMapper.selectList(
                        new LambdaQueryWrapper<Resume>()
                                .eq(Resume::getUserId, userId)
                                .orderByDesc(Resume::getId))
                .stream()
                .map(r -> new ResumeVO(r.getName(), r.getId(), r.getUserId(), r.getTextLength(), r.getInterviewStatus(), r.getAsyncTaskStatus()))
                .collect(Collectors.toList());
    }
}
