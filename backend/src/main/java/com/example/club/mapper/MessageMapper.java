package com.example.club.mapper;

import com.example.club.entity.Message;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface MessageMapper {

    @Insert("""
            INSERT INTO message (user_id, content, is_read)
            VALUES (#{userId}, #{content}, #{isRead})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Message message);

    @Select("""
            SELECT id, user_id AS userId, content, is_read AS isRead, create_time AS createTime
            FROM message
            WHERE user_id = #{userId}
            ORDER BY id DESC
            LIMIT 50
            """)
    List<Message> findRecent(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM message WHERE user_id = #{userId} AND is_read = 0")
    long countUnread(@Param("userId") Long userId);

    @Update("UPDATE message SET is_read = 1 WHERE id = #{id} AND user_id = #{userId}")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE message SET is_read = 1 WHERE user_id = #{userId} AND is_read = 0")
    int markAllRead(@Param("userId") Long userId);
}
