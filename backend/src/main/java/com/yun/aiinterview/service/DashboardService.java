package com.yun.aiinterview.service;

import com.yun.aiinterview.entity.Appointment;
import com.yun.aiinterview.entity.InterviewRecord;
import com.yun.aiinterview.mapper.AppointmentMapper;
import com.yun.aiinterview.mapper.InterviewRecordMapper;
import com.yun.aiinterview.pojo.vo.DashboardStatsVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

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
 * 工作台统计：约面进度 + 近 14 天完成人数趋势。
 * 约面时间是截止时间，不统计未来排期；只统计实际完成的记录，方便管理员回看录像。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DashboardService {

    /** 趋势图窗口天数（含今天） */
    private static final int TREND_DAYS = 14;

    private final AppointmentMapper appointmentMapper;
    private final InterviewRecordMapper recordMapper;

    public DashboardStatsVO stats() {
        List<Appointment> appointments = appointmentMapper.selectList(null);
        List<Appointment> active = appointments.stream()
                .filter(a -> !Appointment.STATUS_CANCELLED.equals(a.getStatus()))
                .toList();

        long totalAppointments = active.size();

        // 会话侧：完成人数（有 FINISHED 记录）、进行中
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

        return new DashboardStatsVO(
                totalAppointments,
                awaitingExam,
                inProgress,
                completedIds.size(),
                buildCompletionTrend(records));
    }

    /**
     * 近 14 天完成趋势：柱状为每日完成人数，折线为累计完成人数。
     * 完成日期优先取结束时间，缺失时退到更新时间 / 创建时间。
     */
    private List<DashboardStatsVO.CompletionDayVO> buildCompletionTrend(List<InterviewRecord> records) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(TREND_DAYS - 1L);
        Map<LocalDate, Long> countByDay = new TreeMap<>();

        for (InterviewRecord r : records) {
            if (!InterviewRecord.STATUS_FINISHED.equals(r.getSessionStatus())) {
                continue;
            }
            LocalDateTime finishedAt = r.getEndTime() != null ? r.getEndTime()
                    : (r.getUpdateTime() != null ? r.getUpdateTime() : r.getCreateTime());
            if (finishedAt == null) {
                continue;
            }
            LocalDate day = finishedAt.toLocalDate();
            countByDay.merge(day, 1L, Long::sum);
        }

        // 窗口开始前已完成的人计入累计基数，保证折线代表总累计进度
        long cumulative = countByDay.entrySet().stream()
                .filter(e -> e.getKey().isBefore(start))
                .mapToLong(Map.Entry::getValue)
                .sum();
        List<DashboardStatsVO.CompletionDayVO> trend = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(today); d = d.plusDays(1)) {
            long count = countByDay.getOrDefault(d, 0L);
            cumulative += count;
            trend.add(new DashboardStatsVO.CompletionDayVO(
                    d.toString(),
                    String.format("%02d-%02d", d.getMonthValue(), d.getDayOfMonth()),
                    count,
                    cumulative));
        }
        return trend;
    }
}