package com.example.club.mapper;

import com.example.club.dto.AdminStats;
import com.example.club.dto.ClubCount;
import com.example.club.dto.PublicityView;
import com.example.club.dto.StatusCount;
import com.example.club.dto.TrendPoint;
import com.example.club.entity.Application;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface ApplicationMapper {

    String SELECT_VIEW = """
            SELECT a.id,
                   a.student_id    AS studentId,
                   u.real_name     AS studentName,
                   a.club_id       AS clubId,
                   c.name          AS clubName,
                   a.activity_name AS activityName,
                   a.location,
                   a.budget,
                   a.reason,
                   a.attachment_path AS attachmentPath,
                   a.reminded,
                   a.escalated,
                   a.escalated_at AS escalatedAt,
                   a.status,
                   a.reject_reason AS rejectReason,
                   a.created_at    AS createdAt,
                   a.updated_at    AS updatedAt
            FROM application a
            JOIN `user` u ON u.id = a.student_id
            LEFT JOIN club c ON c.id = a.club_id
            """;

    @Select(SELECT_VIEW + " WHERE a.student_id = #{studentId} ORDER BY a.id DESC")
    List<Application> findByStudentId(@Param("studentId") Long studentId);

    @Select(SELECT_VIEW + " WHERE a.status = 0 AND a.club_id = #{clubId} ORDER BY a.id ASC")
    List<Application> findPendingByClub(@Param("clubId") Long clubId);

    @Select(SELECT_VIEW + " WHERE a.status = 1 ORDER BY a.id ASC")
    List<Application> findPendingForTeacher();

    @Select(SELECT_VIEW + " WHERE a.id = #{id}")
    Application findById(@Param("id") Long id);

    /** 管理员看板：全部申请（只读，不再分页使用，保留给简单场景） */
    @Select(SELECT_VIEW + " ORDER BY a.id DESC")
    List<Application> findAll();

    /** 学生分页：status 传 -1 表示全部，keyword 传空串表示不过滤 */
    @Select(SELECT_VIEW + """
            WHERE a.student_id = #{studentId}
              AND (#{status} < 0 OR a.status = #{status})
              AND (#{keyword} = ''
                   OR a.activity_name LIKE CONCAT('%', #{keyword}, '%')
                   OR a.location LIKE CONCAT('%', #{keyword}, '%'))
            ORDER BY a.id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<Application> findPageByStudent(@Param("studentId") Long studentId,
                                        @Param("status") Integer status,
                                        @Param("keyword") String keyword,
                                        @Param("offset") int offset,
                                        @Param("size") int size);

    @Select("""
            SELECT COUNT(*)
            FROM application a
            WHERE a.student_id = #{studentId}
              AND (#{status} < 0 OR a.status = #{status})
              AND (#{keyword} = ''
                   OR a.activity_name LIKE CONCAT('%', #{keyword}, '%')
                   OR a.location LIKE CONCAT('%', #{keyword}, '%'))
            """)
    long countByStudent(@Param("studentId") Long studentId,
                        @Param("status") Integer status,
                        @Param("keyword") String keyword);

    /** 管理员分页筛选：按活动名 / 场地 / 申请人姓名搜索 */
    @Select(SELECT_VIEW + """
            WHERE (#{status} < 0 OR a.status = #{status})
              AND (#{keyword} = ''
                   OR a.activity_name LIKE CONCAT('%', #{keyword}, '%')
                   OR a.location LIKE CONCAT('%', #{keyword}, '%')
                   OR u.real_name LIKE CONCAT('%', #{keyword}, '%'))
            ORDER BY a.id DESC
            LIMIT #{size} OFFSET #{offset}
            """)
    List<Application> findPageAll(@Param("status") Integer status,
                                  @Param("keyword") String keyword,
                                  @Param("offset") int offset,
                                  @Param("size") int size);

    @Select("""
            SELECT COUNT(*)
            FROM application a
            JOIN `user` u ON u.id = a.student_id
            WHERE (#{status} < 0 OR a.status = #{status})
              AND (#{keyword} = ''
                   OR a.activity_name LIKE CONCAT('%', #{keyword}, '%')
                   OR a.location LIKE CONCAT('%', #{keyword}, '%')
                   OR u.real_name LIKE CONCAT('%', #{keyword}, '%'))
            """)
    long countAllFiltered(@Param("status") Integer status,
                          @Param("keyword") String keyword);

    /** 导出用：与列表相同的筛选条件，但不分页 */
    @Select(SELECT_VIEW + """
            WHERE (#{status} < 0 OR a.status = #{status})
              AND (#{keyword} = ''
                   OR a.activity_name LIKE CONCAT('%', #{keyword}, '%')
                   OR a.location LIKE CONCAT('%', #{keyword}, '%')
                   OR u.real_name LIKE CONCAT('%', #{keyword}, '%'))
            ORDER BY a.id DESC
            """)
    List<Application> findFiltered(@Param("status") Integer status,
                                   @Param("keyword") String keyword);

    /** 管理员统计：与筛选条件无关，固定统计全系统 */
    @Select("""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(a.status IN (0, 1)), 0) AS pending,
                   COALESCE(SUM(a.status = 2), 0)     AS approved,
                   COALESCE(SUM(a.status IN (3, 4)), 0) AS rejected,
                   COALESCE(SUM(a.status = 5), 0)     AS withdrawn
            FROM application a
            """)
    AdminStats stats();

    // ------------------------------------------------------------------
    // 管理员图表聚合
    // ------------------------------------------------------------------
    @Select("SELECT status, COUNT(*) AS total FROM application GROUP BY status ORDER BY status")
    List<StatusCount> countByStatus();

    @Select("""
            SELECT a.club_id AS clubId, c.name AS clubName, COUNT(*) AS total
            FROM application a
            JOIN club c ON c.id = a.club_id
            GROUP BY a.club_id, c.name
            ORDER BY total DESC
            """)
    List<ClubCount> countByClub();

    /** 近 7 天每天提交的申请数（没有数据的日期由 Java 补 0） */
    @Select("""
            SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS date, COUNT(*) AS total
            FROM application
            WHERE created_at >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
            GROUP BY DATE_FORMAT(created_at, '%Y-%m-%d')
            ORDER BY DATE_FORMAT(created_at, '%Y-%m-%d')
            """)
    List<TrendPoint> countTrend();

    /** 公示列表：所有已通过（状态 2）的申请，公开字段 */
    @Select("""
            SELECT a.id,
                   a.activity_name AS activityName,
                   u.real_name     AS studentName,
                   c.name          AS clubName,
                   a.location,
                   DATE_FORMAT(a.updated_at, '%Y-%m-%d %H:%i') AS publishedAt
            FROM application a
            JOIN `user` u ON u.id = a.student_id
            LEFT JOIN club c ON c.id = a.club_id
            WHERE a.status = 2
            ORDER BY a.updated_at DESC
            """)
    List<PublicityView> findPublicity();

    @Insert("""
            INSERT INTO application
                (student_id, club_id, activity_name, location,
                 budget, reason, attachment_path, status, reject_reason)
            VALUES
                (#{studentId}, #{clubId}, #{activityName}, #{location},
                 #{budget,jdbcType=DECIMAL}, #{reason,jdbcType=VARCHAR},
                 #{attachmentPath,jdbcType=VARCHAR}, #{status},
                 #{rejectReason,jdbcType=VARCHAR})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Application application);

    /** 学生修改被退回 / 已撤回的申请，重新回到待社团初审并清空旧意见 */
    @Update("""
            UPDATE application
            SET activity_name = #{activityName},
                location = #{location},
                budget = #{budget,jdbcType=DECIMAL},
                reason = #{reason,jdbcType=VARCHAR},
                attachment_path = #{attachmentPath,jdbcType=VARCHAR},
                status = 0,
                reject_reason = NULL,
                reminded = 0,
                escalated = 0,
                escalated_at = NULL,
                updated_at = NOW()
            WHERE id = #{id}
              AND student_id = #{studentId}
              AND status IN (3, 4, 5)
            """)
    int updateContent(@Param("id") Long id,
                      @Param("studentId") Long studentId,
                      @Param("activityName") String activityName,
                      @Param("location") String location,
                      @Param("budget") BigDecimal budget,
                      @Param("reason") String reason,
                      @Param("attachmentPath") String attachmentPath);

    /** 学生撤回待审批的申请 */
    @Update("""
            UPDATE application
            SET status = 5,
                updated_at = NOW()
            WHERE id = #{id}
              AND student_id = #{studentId}
              AND status IN (0, 1)
            """)
    int withdraw(@Param("id") Long id, @Param("studentId") Long studentId);

    /** 带前置状态条件的流转，避免两个人同时审批同一张申请 */
    @Update("""
            UPDATE application
            SET status = #{toStatus},
                reject_reason = #{rejectReason,jdbcType=VARCHAR},
                reminded = 0,
                escalated = 0,
                escalated_at = NULL,
                updated_at = NOW()
            WHERE id = #{id}
              AND status = #{fromStatus}
            """)
    int updateStatus(@Param("id") Long id,
                     @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus,
                     @Param("rejectReason") String rejectReason);

    // ------------------------------------------------------------------
    // 超时扫描（只处理待初审 / 待复审，且还没发过对应通知的）
    // ------------------------------------------------------------------
    @Select(SELECT_VIEW + """
            WHERE a.status IN (0, 1)
              AND a.reminded = 0
              AND a.updated_at <= DATE_SUB(NOW(), INTERVAL #{minutes} MINUTE)
            ORDER BY a.updated_at ASC
            """)
    List<Application> findRemindCandidates(@Param("minutes") long minutes);

    @Select(SELECT_VIEW + """
            WHERE a.status IN (0, 1)
              AND a.escalated = 0
              AND a.updated_at <= DATE_SUB(NOW(), INTERVAL #{minutes} MINUTE)
            ORDER BY a.updated_at ASC
            """)
    List<Application> findEscalateCandidates(@Param("minutes") long minutes);

    // updated_at 显式赋值为自身，避免被 ON UPDATE CURRENT_TIMESTAMP 刷新，
    // 否则“标记已催办”会把 48h 计时重置，72h 升级就永远推迟。
    @Update("UPDATE application SET reminded = 1, updated_at = updated_at WHERE id = #{id} AND reminded = 0")
    int markReminded(@Param("id") Long id);

    @Update("""
            UPDATE application
            SET escalated = 1,
                escalated_at = NOW(),
                updated_at = updated_at
            WHERE id = #{id}
              AND escalated = 0
            """)
    int markEscalated(@Param("id") Long id);
}
