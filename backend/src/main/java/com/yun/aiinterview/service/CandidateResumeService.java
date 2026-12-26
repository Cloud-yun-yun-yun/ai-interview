package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.CandidateResume;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.mapper.CandidateResumeMapper;
import com.yun.aiinterview.pojo.vo.CandidateResumeVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 候选人简历：管理端上传解析、列表。暂不绑定用户与约面，先做简历库。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CandidateResumeService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "md", "markdown", "txt", "html", "htm", "doc", "docx");

    private final CandidateResumeMapper candidateResumeMapper;
    private final FileService fileService;

    public CandidateResumeVO upload(MultipartFile file) {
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
        Long exists = candidateResumeMapper.selectCount(
                new LambdaQueryWrapper<CandidateResume>().eq(CandidateResume::getFileHash, fileHash));
        if (exists != null && exists > 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "该简历已上传过，请勿重复上传");
        }

        String text = fileService.parseText(file);
        if (text == null || text.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "未能从文件中提取到文本，可能是扫描件或文件损坏");
        }
        if (text.length() > CandidateResume.MAX_TEXT_LENGTH) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "文本过长（" + text.length() + " 字符），请上传精简版简历");
        }

        String name = originalFilename.substring(0, originalFilename.lastIndexOf('.'));
        if (name.isBlank()) {
            name = originalFilename;
        }

        CandidateResume resume = CandidateResume.builder()
                .name(name)
                .fileHash(fileHash)
                .content(text)
                .textLength(text.length())
                .build();
        candidateResumeMapper.insert(resume);
        log.info("候选人简历上传完成：id={}, name={}, 文本长度={}", resume.getId(), name, text.length());
        return toVO(resume);
    }

    public List<CandidateResumeVO> list() {
        return candidateResumeMapper.selectList(
                        new LambdaQueryWrapper<CandidateResume>().orderByDesc(CandidateResume::getId))
                .stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private CandidateResumeVO toVO(CandidateResume resume) {
        return new CandidateResumeVO(resume.getId(), resume.getName(),
                resume.getTextLength(), resume.getCreateTime());
    }

    private static String extensionOf(String filename) {
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }
}