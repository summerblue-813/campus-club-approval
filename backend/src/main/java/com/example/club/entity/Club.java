package com.example.club.entity;

/**
 * 社团。leader_id 指向负责人账号；负责人所属社团通过 user.club_id 同步维护。
 */
public class Club {

    private Long id;
    private String name;
    private String description;
    private Long leaderId;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getLeaderId() {
        return leaderId;
    }

    public void setLeaderId(Long leaderId) {
        this.leaderId = leaderId;
    }
}
