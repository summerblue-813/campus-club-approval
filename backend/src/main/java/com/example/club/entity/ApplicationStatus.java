package com.example.club.entity;

/**
 * 六种审批状态：
 *
 * <pre>
 * 0 待社团初审 --社团通过--> 1 待团委审批 --团委通过--> 2 已通过
 *      |                        |
 *      |--社团退回--> 3 社团退回待修改
 *      |--团委驳回--> 4 团委驳回待修改
 *
 * 3 / 4 / 5 --学生修改并重新提交--> 0 待社团初审
 * 0 / 1     --学生撤回--> 5 已撤回
 * </pre>
 */
public enum ApplicationStatus {

    PENDING_CLUB(0, "待社团初审"),
    PENDING_TEACHER(1, "待团委审批"),
    APPROVED(2, "已通过"),
    CLUB_REJECTED(3, "社团退回"),
    TEACHER_REJECTED(4, "团委驳回"),
    WITHDRAWN(5, "已撤回");

    private final int code;
    private final String label;

    ApplicationStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}
