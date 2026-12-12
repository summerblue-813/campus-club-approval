package com.example.club.dto;

/** 导出文件：文件名、Content-Type 和内容 */
public record ExportFile(String filename, String contentType, byte[] content) {
}
