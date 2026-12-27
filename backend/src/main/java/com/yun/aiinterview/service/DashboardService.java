package com.yun.aiinterview.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yun.aiinterview.entity.Appointment;
import com.yun.aiinterview.entity.InterviewRecord;
import com.yun.aiinterview.entity.InviteCode;
import com.yun.aiinterview.mapper.AppointmentMapper;
import com.yun.aiinterview.mapper.InterviewRecordMapper;
import com.yun.aiinterview.mapper.InviteCodeMapper;
import com.yun.aiinterview.pojo.vo.DashboardStatsVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 工作台统计：只回答三个问题 —— 还有多少码可用、多少人还没面、多少人面完了。
 * 不统计得分（评分不做），不统计比例，不做趋势（数据量还撑不起趋势解读）。
 * 全部走 MyBatis-Plus 条件查询，小数据量在内存里聚合。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DashboardService {

    private final InviteCodeMapper inviteCodeMapper;
    private final AppointmentMapper appointmentMapper;
    private final InterviewRecordMapper recordMapper;

    public DashboardStatsVO stats() {
        LocalDateTime now = LocalDateTime.now();

        // 1) 可用邀请码：启用 + 未过期 + 还没分配给人
        Long available = inviteCodeMapper.selectCount(new LambdaQueryWrapper<InviteCode>()
                .eq(InviteCode::getEnabled, true)
                .isNull(InviteCode::getAppointmentId)
                .and(w -> w.isNull(InviteCode::getExpireAt).or().gt(InviteCode::getExpireAt, now)));

        List<Appointment> appointments = appointmentMapper.selectList(null);
        List<Appointment> active = appointments.stream()
                .filter(a -> !Appointment.STATUS_CANCELLED.equals(a.getStatus()))
                .toList();

        long pendingInvite = active.stream()
                .filter(a -> Appointment.STATUS_PENDING.equals(a.getStatus())).count();

        // 3) 会话侧：完成人数（有 FINISHED 记录）、进行中
        List<InterviewRecord> records = recordMapper.selectList(null);
        Set<Long> completedIds = records.stream()
                .filter(r -> InterviewRecord.STATUS_FINISHED.equals(r.getSessionStatus())
                        && r.getAppointmentId() != null)
                .map(InterviewRecord::getAppointmentId)
                .collect(Collectors.toCollection(HashSet::new));
        Set<Long> inProgressIds = records.stream()
                .filter(r -> InterviewRecord.STATUS_IN_PROGRESS.equals(r.getSessionStatus())
                        && r.getAppointmentId() != null)
                .map(InterviewRecord::getAppointmentId)
                .collect(Collectors.toCollection(HashSet::new));
        long inProgress = inProgressIds.size();

        // 约面被标记已完成的也算“面完了”，避免只依赖记录表导致口径漏人
        active.stream()
                .filter(a -> Appointment.STATUS_COMPLETED.equals(a.getStatus()))
                .map(Appointment::getId)
                .forEach(completedIds::add);

        // 待面试 = 已发码但还没考完、也没在考；中断过的会回到这里（可以重考）
        long awaitingExam = active.stream()
                .filter(a -> Appointment.STATUS_CONFIRMED.equals(a.getStatus()))
                .filter(a -> !completedIds.contains(a.getId()) && !inProgressIds.contains(a.getId()))
                .count();

        // 4) 未来 14 天面试排期：哪天有几个人面，HR 看这个避开撞车
        LocalDate today = LocalDate.now();
        LocalDate lastDay = today.plusDays(13);
        Map<LocalDate, List<String>> namesByDay = new TreeMap<>();
        for (LocalDate d = today; !d.isAfter(lastDay); d = d.plusDays(1)) {
            namesByDay.put(d, new ArrayList<>());
        }
        for (Appointment a : active) {
            if (a.getInterviewTime() == null) {
                continue;
            }
            List<String> bucket = namesByDay.get(a.getInterviewTime().toLocalDate());
            if (bucket != null) {
                bucket.add(a.getCandidateName() == null ? "未命名候选人" : a.getCandidateName());
            }
        }
        List<DashboardStatsVO.ScheduleDayVO> schedule = new ArrayList<>();
        namesByDay.forEach((d, names) -> schedule.add(new DashboardStatsVO.ScheduleDayVO(
                d.toString(),
                String.format("%02d-%02d", d.getMonthValue(), d.getDayOfMonth()),
                weekdayCn(d.getDayOfWeek()),
                names.size(),
                names)));

        // 6) 面试记录状态构成：看还有多少条没看、多少条挂着没面完
        DashboardStatsVO.RecordStatusVO recordStatus = new DashboardStatsVO.RecordStatusVO(
                records.stream().filter(r -> InterviewRecord.STATUS_FINISHED.equals(r.getSessionStatus())).count(),
                records.stream().filter(r -> InterviewRecord.STATUS_IN_PROGRESS.equals(r.getSessionStatus())).count(),
                records.stream().filter(r -> InterviewRecord.STATUS_ABORTED.equals(r.getSessionStatus())).count(),
                records.stream().filter(r -> InterviewRecord.STATUS_CREATED.equals(r.getSessionStatus())).count());

        return new DashboardStatsVO(
                available == null ? 0 : available,
                pendingInvite,
                awaitingExam,
                inProgress,
                completedIds.size(),
                schedule,
                recordStatus);
    }

    private static String weekdayCn(DayOfWeek dow) {
        return switch (dow) {
            case MONDAY -> "周一";
            case TUESDAY -> "周二";
            case WEDNESDAY -> "周三";
            case THURSDAY -> "周四";
            case FRIDAY -> "周五";
            case SATURDAY -> "周六";
            case SUNDAY -> "周日";
        };
    }
}
