package com.example.club.mapper;

import com.example.club.dto.ObjectionView;
import com.example.club.entity.Objection;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ObjectionMapper {

    String OBJECTION_VIEW = """
            SELECT o.id,
                   o.application_id AS applicationId,
                   a.activity_name  AS activityName,
                   u.real_name      AS studentName,
                   c.name           AS clubName,
                   a.status         AS applicationStatus,
                   o.reason,
                   o.submitter_name AS submitterName,
                   o.status,
                   o.handle_note    AS handleNote,
                   h.real_name      AS handledByName,
                   o.created_at     AS createdAt,
                   o.handled_at     AS handledAt
            FROM objection o
            JOIN application a ON a.id = o.application_id
            JOIN `user` u ON u.id = a.student_id
            LEFT JOIN club c ON c.id = a.club_id
            LEFT JOIN `user` h ON h.id = o.handler_id
            """;

    @Insert("""
            INSERT INTO objection
                (application_id, submitter_id, submitter_name, reason, status)
            VALUES
                (#{applicationId}, #{submitterId,jdbcType=BIGINT},
                 #{submitterName,jdbcType=VARCHAR}, #{reason}, #{status})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Objection objection);

    @Select("""
            SELECT id, application_id AS applicationId, submitter_id AS submitterId,
                   submitter_name AS submitterName, reason, status,
                   handle_note AS handleNote, handler_id AS handlerId,
                   handled_at AS handledAt, created_at AS createdAt
            FROM objection
            WHERE id = #{id}
            """)
    Objection findById(@Param("id") Long id);

    /** 待处理的排前面，其余按时间倒序 */
    @Select(OBJECTION_VIEW + " ORDER BY (o.status = 0) DESC, o.id DESC")
    List<ObjectionView> findAllViews();

    @Select(OBJECTION_VIEW + " WHERE o.id = #{id}")
    ObjectionView findViewById(@Param("id") Long id);

    /** 只处理待处理状态的异议，返回 0 说明已被别人处理 */
    @Update("""
            UPDATE objection
            SET status = #{status},
                handle_note = #{handleNote,jdbcType=VARCHAR},
                handler_id = #{handlerId},
                handled_at = NOW()
            WHERE id = #{id}
              AND status = 0
            """)
    int markHandled(@Param("id") Long id,
                    @Param("status") Integer status,
                    @Param("handleNote") String handleNote,
                    @Param("handlerId") Long handlerId);
}
