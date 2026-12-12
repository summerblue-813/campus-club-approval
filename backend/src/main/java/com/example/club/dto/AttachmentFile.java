package com.example.club.dto;

import java.nio.file.Path;

/** 下载附件时用到的文件信息 */
public record AttachmentFile(Path path, String contentType, String filename) {
}
