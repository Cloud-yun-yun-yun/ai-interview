package com.yun.aiinterview.controller.admin;

import com.yun.aiinterview.pojo.dto.AppointmentCreateDTO;
import com.yun.aiinterview.pojo.dto.AppointmentSendInviteDTO;
import com.yun.aiinterview.pojo.vo.AppointmentVO;
import com.yun.aiinterview.result.Result;
import com.yun.aiinterview.service.AppointmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端：约面管理。一个人一条，简历挂在这里，邀请码发在这里。
 */
@RestController
@RequestMapping("/api/admin/appointment")
@Slf4j
@RequiredArgsConstructor
public class AdminAppointmentController {

    private final AppointmentService appointmentService;

    @GetMapping("/list")
    public Result<List<AppointmentVO>> list() {
        return Result.success(appointmentService.list());
    }

    @PostMapping("/create")
    public Result<Long> create(@Valid @RequestBody AppointmentCreateDTO dto) {
        return Result.success(appointmentService.create(dto));
    }

    /** 发送邀请码：只绑码，不消耗次数 */
    @PostMapping("/{id}/send-invite")
    public Result<Void> sendInvite(@PathVariable Long id,
                                   @Valid @RequestBody AppointmentSendInviteDTO dto) {
        appointmentService.sendInvite(id, dto);
        return Result.success(null);
    }

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        appointmentService.cancel(id);
        return Result.success(null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        appointmentService.delete(id);
        return Result.success(null);
    }
}