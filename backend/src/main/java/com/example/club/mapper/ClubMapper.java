package com.example.club.mapper;

import com.example.club.dto.ClubView;
import com.example.club.entity.Club;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ClubMapper {

    String CLUB_VIEW = """
            SELECT c.id,
                   c.name,
                   c.description,
                   c.leader_id AS leaderId,
                   u.real_name AS leaderName,
                   (SELECT COUNT(*) FROM `user` m WHERE m.club_id = c.id) AS memberCount,
                   (SELECT COUNT(*) FROM application a WHERE a.club_id = c.id) AS applicationCount
            FROM club c
            LEFT JOIN `user` u ON u.id = c.leader_id
            """;

    @Select(CLUB_VIEW + " ORDER BY c.id ASC")
    List<ClubView> findAllViews();

    @Select(CLUB_VIEW + " WHERE c.id = #{id}")
    ClubView findViewById(@Param("id") Long id);

    @Select("""
            SELECT id, name, description, leader_id AS leaderId
            FROM club
            WHERE id = #{id}
            """)
    Club findById(@Param("id") Long id);

    @Select("""
            SELECT id, name, description, leader_id AS leaderId
            FROM club
            WHERE leader_id = #{leaderId}
            LIMIT 1
            """)
    Club findByLeaderId(@Param("leaderId") Long leaderId);

    @Select("SELECT COUNT(*) FROM club WHERE name = #{name} AND id <> #{excludeId}")
    int countByName(@Param("name") String name, @Param("excludeId") Long excludeId);

    @Insert("""
            INSERT INTO club (name, description, leader_id)
            VALUES (#{name}, #{description,jdbcType=VARCHAR}, #{leaderId,jdbcType=BIGINT})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Club club);

    @Update("""
            UPDATE club
            SET name = #{name},
                description = #{description,jdbcType=VARCHAR},
                leader_id = #{leaderId,jdbcType=BIGINT}
            WHERE id = #{id}
            """)
    int update(Club club);

    /** 把负责人归属的社团同步到 user.club_id，保证初审范围一致 */
    @Update("UPDATE `user` SET club_id = #{clubId} WHERE id = #{userId}")
    int bindUserClub(@Param("userId") Long userId, @Param("clubId") Long clubId);

    /** 更换负责人后，清掉旧负责人的社团归属（仅当他仍挂在这个社团时） */
    @Update("UPDATE `user` SET club_id = NULL WHERE id = #{userId} AND club_id = #{clubId}")
    int unbindUserClub(@Param("userId") Long userId, @Param("clubId") Long clubId);

    @Update("UPDATE club SET leader_id = #{leaderId,jdbcType=BIGINT} WHERE id = #{clubId}")
    int updateLeader(@Param("clubId") Long clubId, @Param("leaderId") Long leaderId);
}
