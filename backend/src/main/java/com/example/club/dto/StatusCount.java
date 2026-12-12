package com.example.club.dto;

/** 按状态聚合的申请数 */
public class StatusCount {

    private Integer status;
    private Long total;

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
