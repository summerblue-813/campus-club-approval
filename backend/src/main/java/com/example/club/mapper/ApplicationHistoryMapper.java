package com.example.club.mapper;

import com.example.club.dto.ApplicationHistoryView;
import com.example.club.entity.ApplicationHistory;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ApplicationHistoryMapper {

    @Insert("""
            INSERT INTO application_history
                (application_id, action, from_status, to_status,
                 operator_id, operator_name, operator_role, note)
            VALUES
                (#{applicationId}, #{action}, #{fromStatus,jdbcType=TINYINT}, #{toStatus},
                 #{operatorId,jdbcType=BIGINT}, #{operatorName,jdbcType=VARCHAR},
                 #{operatorRole,jdbcType=VARCHAR}, #{note,jdbcType=VARCHAR})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ApplicationHistory history);

    @Select("""
            SELECT id,
                   action,
                   from_status    AS fromStatus,
                   to_status      AS toStatus,
                   operator_name  AS operatorName,
                   operator_role  AS operatorRole,
                   note,
                   DATE_FORMAT(created_at, '%Y-%m-%d %H:%i') AS createdAt
            FROM application_history
            WHERE application_id = #{applicationId}
            ORDER BY id ASC
            """)
    List<ApplicationHistoryView> findByApplicationId(@Param("applicationId") Long applicationId);
}
