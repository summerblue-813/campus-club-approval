package com.example.club.mapper;

import com.example.club.entity.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserMapper {

    String USER_VIEW = """
            SELECT u.id, u.username, u.password,
                   u.real_name AS realName, u.role,
                   u.club_id   AS clubId, c.name AS clubName,
                   u.enabled
            FROM `user` u
            LEFT JOIN club c ON c.id = u.club_id
            """;

    @Select(USER_VIEW + " WHERE u.username = #{username} AND u.password = #{password} LIMIT 1")
    User findByUsernameAndPassword(@Param("username") String username,
                                   @Param("password") String password);

    @Select(USER_VIEW + " WHERE u.id = #{id}")
    User findById(@Param("id") Long id);

    @Select(USER_VIEW + " WHERE u.username = #{username}")
    User findByUsername(@Param("username") String username);

    @Select(USER_VIEW + """
            WHERE u.club_id = #{clubId}
              AND u.role = 'CLUB_LEADER'
              AND u.enabled = 1
            ORDER BY u.id ASC
            """)
    List<User> findEnabledClubLeaders(@Param("clubId") Long clubId);

    @Select(USER_VIEW + """
            WHERE u.role = #{role}
              AND u.enabled = 1
            ORDER BY u.id ASC
            """)
    List<User> findEnabledByRole(@Param("role") String role);

    @Select(USER_VIEW + " ORDER BY u.id ASC")
    List<User> findAll();

    @Insert("""
            INSERT INTO `user` (username, password, real_name, role, club_id, enabled)
            VALUES (#{username}, #{password}, #{realName}, #{role},
                    #{clubId,jdbcType=BIGINT}, #{enabled})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(User user);

    @Update("""
            UPDATE `user`
            SET real_name = #{realName},
                role = #{role},
                club_id = #{clubId,jdbcType=BIGINT},
                enabled = #{enabled}
            WHERE id = #{id}
            """)
    int updateProfile(User user);

    @Update("UPDATE `user` SET password = #{password} WHERE id = #{id}")
    int updatePassword(@Param("id") Long id, @Param("password") String password);
}
