package com.yun.aiinterview.controller.user;

import com.yun.aiinterview.entity.KnowledgeBase;
import com.yun.aiinterview.handler.BusinessException;
import com.yun.aiinterview.pojo.dto.ModelEndpointConfig;
import com.yun.aiinterview.pojo.vo.KnowledgeBaseVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.KnowledgeBaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/user/kbs")
@Slf4j
@RequiredArgsConstructor
public class KnowledgeBasesController {

    private final KnowledgeBaseService knowledgeBaseService;

    /**
     * 上传知识库文件，同时带上本次使用的嵌入模型配置（前端传，后端不存）。
     */
    @PostMapping("/upload")
    public Result<Long> uploadFile(@RequestParam("file") MultipartFile file,
                                   @RequestParam(value = "embeddingBaseUrl", required = false) String embeddingBaseUrl,
                                   @RequestParam(value = "embeddingApiKey", required = false) String embeddingApiKey,
                                   @RequestParam(value = "embeddingModel", required = false) String embeddingModel,
                                   @RequestParam(value = "embeddingDimensions", required = false) Integer embeddingDimensions) {
        if (embeddingBaseUrl == null || embeddingBaseUrl.isBlank()
                || embeddingApiKey == null || embeddingApiKey.isBlank()
                || embeddingModel == null || embeddingModel.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "缺少嵌入模型配置：请先在模型配置里填写嵌入模型的 Base URL、API Key 与模型名称");
        }
        ModelEndpointConfig embeddingConfig = new ModelEndpointConfig();
        embeddingConfig.setBaseUrl(embeddingBaseUrl);
        embeddingConfig.setApiKey(embeddingApiKey);
        embeddingConfig.setModel(embeddingModel);
        embeddingConfig.setDimensions(embeddingDimensions);

        KnowledgeBase kb = knowledgeBaseService.upload(file, embeddingConfig);
        return Result.success(kb.getId());
    }

    /**
     * 重新向量化：body 直接是嵌入模型配置（baseUrl / apiKey / model / dimensions）。
     */
    @PostMapping("/{id}/revectorize")
    public Result<Void> revectorize(@PathVariable Long id,
                                    @RequestBody(required = false) ModelEndpointConfig embeddingConfig) {
        knowledgeBaseService.revectorize(id, embeddingConfig);
        return Result.success();
    }

    @GetMapping("/list")
    public Result<List<KnowledgeBaseVO>> listKnowledgeBases() {
        return Result.success(knowledgeBaseService.listKnowledgeBases());
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteKnowledgeBase(@PathVariable Long id) {
        knowledgeBaseService.deleteKnowledgeBase(id);
        return Result.success();
    }
}