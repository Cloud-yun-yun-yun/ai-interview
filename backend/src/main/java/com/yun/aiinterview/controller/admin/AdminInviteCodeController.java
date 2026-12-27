package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.dto.InviteCodeCreateDTO;
import com.yun.aiinterview.pojo.vo.InviteCodeVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.InviteCodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：邀请码生成。
 */
@RestController
@RequestMapping("/api/admin/invite-code")
@Slf4j
@RequiredArgsConstructor
public class AdminInviteCodeController {

    private final InviteCodeService inviteCodeService;

    @GetMapping("/list")
    public Result<List<InviteCodeVO>> list() {
        return Result.success(inviteCodeService.list());
    }

    @PostMapping("/create")
    public Result<InviteCodeVO> create(@Valid @RequestBody InviteCodeCreateDTO dto) {
        return Result.success(inviteCodeService.create(dto));
    }

    /** 启用/禁用：禁用后这个码就发不出去，有效期与使用记录保留 */
    @PutMapping("/{id}/enabled")
    public Result<Void> setEnabled(@PathVariable Long id, @RequestParam boolean enabled) {
        inviteCodeService.setEnabled(id, enabled);
        return Result.success(null);
    }
}