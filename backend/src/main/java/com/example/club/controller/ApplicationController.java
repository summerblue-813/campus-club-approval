package com.example.club.controller;

import com.example.club.dto.ApplicationHistoryView;
import com.example.club.dto.AttachmentFile;
import com.example.club.dto.CreateApplicationRequest;
import com.example.club.dto.PageResult;
import com.example.club.dto.ReviewRequest;
import com.example.club.entity.Application;
import com.example.club.service.ApplicationService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /** 学生分页查看自己的申请：page / size / status / keyword */
    @GetMapping("/mine")
    public PageResult<Application> mine(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        return applicationService.mine(userId, page, size, status, keyword);
    }

    /** 学生提交申请，落到自己所属社团，状态默认待社团初审 */
    @PostMapping
    public Application create(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody CreateApplicationRequest request) {
        return applicationService.create(userId, request);
    }

    /** 学生修改被退回 / 已撤回的申请，重新提交到社团初审 */
    @PutMapping("/{id}")
    public Application update(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id,
            @RequestBody CreateApplicationRequest request) {
        return applicationService.update(userId, id, request);
    }

    /** 学生撤回审批中的申请 */
    @PostMapping("/{id}/withdraw")
    public Application withdraw(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id) {
        return applicationService.withdraw(userId, id);
    }

    /** 社团负责人查看本社团待初审的申请 */
    @GetMapping("/club/pending")
    public List<Application> clubPending(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return applicationService.clubPending(userId);
    }

    /** 社团负责人初审：通过 / 退回 */
    @PostMapping("/{id}/club-review")
    public Application clubReview(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id,
            @RequestBody ReviewRequest request) {
        return applicationService.clubReview(userId, id, request);
    }

    /** 团委老师查看社团初审通过的申请 */
    @GetMapping("/pending")
    public List<Application> pending(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return applicationService.pending(userId);
    }

    /** 团委老师终审：通过 / 驳回 */
    @PostMapping("/{id}/review")
    public Application review(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id,
            @RequestBody ReviewRequest request) {
        return applicationService.review(userId, id, request);
    }

    /** 申请历史留痕：学生本人 / 团委老师 / 管理员 / 本社团负责人可看 */
    @GetMapping("/{id}/history")
    public List<ApplicationHistoryView> history(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id) {
        return applicationService.history(userId, id);
    }

    /** 学生上传附件（pdf / jpg / jpeg / png / webp，≤10MB），返回相对路径 */
    @PostMapping("/attachment")
    public Map<String, String> uploadAttachment(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestParam("file") MultipartFile file) {
        return Map.of("path", applicationService.uploadAttachment(userId, file));
    }

    /** 下载附件：学生本人 / 本社团负责人 / 团委老师 / 管理员 */
    @GetMapping("/{id}/attachment")
    public ResponseEntity<Resource> downloadAttachment(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id) {
        AttachmentFile file = applicationService.attachment(userId, id);
        Resource resource = new FileSystemResource(file.path());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.filename() + "\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.path().toFile().length())
                .body(resource);
    }
}
