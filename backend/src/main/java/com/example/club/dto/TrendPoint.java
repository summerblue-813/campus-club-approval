package com.example.club.dto;

/** 某一天提交的申请数 */
public class TrendPoint {

    private String date;
    private Long total;

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }
}
