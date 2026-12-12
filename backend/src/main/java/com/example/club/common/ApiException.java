package com.example.club.common;

/**
 * 业务异常：status 直接作为 HTTP 状态码返回，message 返回给前端展示。
 */
public class ApiException extends RuntimeException {

    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
