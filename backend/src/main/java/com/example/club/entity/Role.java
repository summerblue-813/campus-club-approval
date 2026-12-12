package com.example.club.entity;

import java.util.Arrays;

/**
 * 系统角色，数据库 user.role 直接存枚举名。
 *
 * <pre>
 * STUDENT      学生        提交申请、查看本人申请
 * CLUB_LEADER  社团负责人  社团内部把关（下一步：本社团初审）
 * TEACHER      团委老师    查看待审批申请、通过 / 驳回
 * ADMIN        管理员      账号与系统管理（下一步：用户、社团、统计）
 * </pre>
 */
public enum Role {

    STUDENT("学生"),
    CLUB_LEADER("社团负责人"),
    TEACHER("团委老师"),
    ADMIN("管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 按枚举名解析角色，忽略大小写和首尾空格；无法识别时返回 null。
     * 用于拦截库里被写坏或历史遗留的 role 值，避免登录后路由无处可去。
     */
    public static Role fromCode(String code) {
        if (code == null) {
            return null;
        }
        String normalized = code.trim();
        return Arrays.stream(values())
                .filter(role -> role.name().equalsIgnoreCase(normalized))
                .findFirst()
                .orElse(null);
    }
}
