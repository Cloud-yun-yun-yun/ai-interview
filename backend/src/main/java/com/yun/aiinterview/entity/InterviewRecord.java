package com.yun.aiinterview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 企业端面试记录：一次正式考试一条，凭邀请码进入时创建。
 * <p>
 * 与「个人自助会话」({@link VoiceInterviewSession}) 分表存放：
 * 正式考试要计时、有过程与状态流转，之后还要接录像；自助体验只登记方向简历，两者生命周期不同。
 * <p>
 * appointmentId 是逻辑外键（库里不建外键）：记录是历史，约面被改被删也不能让记录消失或丢掉归属。
 * 候选人 / 方向 / 简历 / 计划时长都是快照，保证记录可回看。
 */
@Data
@TableName("interview_record")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewRecord {

    /** 已登记：拿到 sessionId，还没开摄像头 */
    public static final String STATUS_CREATED = "CREATED";
    /** 考试中：已进入考试、开始计时 */
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    /** 正常结束 */
    public static final String STATUS_FINISHED = "FINISHED";
    /** 中途放弃 / 异常断开 */
    public static final String STATUS_ABORTED = "ABORTED";

    /** 录像：未录（本轮不接上传逻辑） */
    public static final String VIDEO_NONE = "NONE";
    public static final String VIDEO_UPLOADING = "UPLOADING";
    public static final String VIDEO_READY = "READY";
    public static final String VIDEO_FAILED = "FAILED";

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会话 UUID，业务键（考试页路径、录像对象路径） */
    private String sessionId;

    /** 逻辑外键 → appointment.id */
    private Long appointmentId;

    /** 候选人姓名快照 */
    private String candidateName;

    /** 候选人手机号快照 */
    private String candidatePhone;

    /** 面试方向 id 快照 */
    private String directionId;

    /** 面试方向名称快照 */
    private String directionName;

    /** 简历 id 快照，可空 */
    private Long resumeId;

    /** 简历名称快照，可空 */
    private String resumeName;

    /** 计划时长（配置快照，15/20/30/45） */
    private Integer durationMinutes;

    /** 实际用时（秒） */
    private Integer durationSeconds;

    /** 进入考试时间 */
    private LocalDateTime startTime;

    /** 结束考试时间 */
    private LocalDateTime endTime;

    /** CREATED / IN_PROGRESS / FINISHED / ABORTED */
    private String sessionStatus;

    /** MinIO 对象键，预留：interview/{sessionId}/recording.webm */
    private String videoObjectKey;

    /** 录像字节数，预留 */
    private Long videoSize;

    /** NONE / UPLOADING / READY / FAILED，预留 */
    private String videoStatus;

    /** 录像上传完成时间，预留 */
    private LocalDateTime videoUploadTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** 录像对象键规则：路径里必须带 sessionId，从记录一定能定位到录像 */
    public static String videoKeyOf(String sessionId) {
        return "interview/" + sessionId + "/recording.webm";
    }
}