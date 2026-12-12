package com.example.club.controller;

import com.example.club.dto.AdminClubRequest;
import com.example.club.dto.AdminStats;
import com.example.club.dto.AdminUserRequest;
import com.example.club.dto.AdminUserUpdateRequest;
import com.example.club.dto.ChartStats;
import com.example.club.dto.ClubView;
import com.example.club.dto.ExportFile;
import com.example.club.dto.HandleObjectionRequest;
import com.example.club.dto.ObjectionView;
import com.example.club.dto.PageResult;
import com.example.club.dto.PasswordResetRequest;
import com.example.club.entity.Application;
import com.example.club.entity.User;
import com.example.club.service.AdminService;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /** 申请列表：分页 + 状态 / 关键词筛选 */
    @GetMapping("/applications")
    public PageResult<Application> applications(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        return adminService.listApplications(userId, page, size, status, keyword);
    }

    /** 申请统计（全系统，不受筛选影响） */
    @GetMapping("/stats")
    public AdminStats stats(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return adminService.stats(userId);
    }

    /** 导出申请列表：沿用列表筛选条件，导出全部匹配行（xlsx / csv） */
    @GetMapping("/applications/export")
    public ResponseEntity<byte[]> exportApplications(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestParam(required = false, defaultValue = "xlsx") String format,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        ExportFile file = adminService.exportApplications(userId, format, status, keyword);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.filename() + "\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.content());
    }

    /** 图表统计：状态分布 / 社团分布 / 近 7 天趋势 */
    @GetMapping("/stats/charts")
    public ChartStats charts(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return adminService.charts(userId);
    }

    /** 公示异议列表：待处理的排前面 */
    @GetMapping("/objections")
    public List<ObjectionView> objections(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return adminService.listObjections(userId);
    }

    /** 处理异议：成立 -> 申请打回团委驳回；不成立 -> 申请保持不变 */
    @PostMapping("/objections/{id}/handle")
    public ObjectionView handleObjection(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id,
            @RequestBody HandleObjectionRequest request) {
        return adminService.handleObjection(userId, id, request);
    }

    /** 用户列表（含社团、启停状态） */
    @GetMapping("/users")
    public List<User> users(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return adminService.listUsers(userId);
    }

    /** 新增用户 */
    @PostMapping("/users")
    public User createUser(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody AdminUserRequest request) {
        return adminService.createUser(userId, request);
    }

    /** 修改用户：姓名、角色、所属社团、启停 */
    @PutMapping("/users/{id}")
    public User updateUser(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id,
            @RequestBody AdminUserUpdateRequest request) {
        return adminService.updateUser(userId, id, request);
    }

    /** 重置密码 */
    @PostMapping("/users/{id}/password")
    public Map<String, Object> resetPassword(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id,
            @RequestBody PasswordResetRequest request) {
        adminService.resetPassword(userId, id, request);
        return Map.of("success", true);
    }

    /** 社团列表（带负责人、成员数、申请数） */
    @GetMapping("/clubs")
    public List<ClubView> clubs(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return adminService.listClubs(userId);
    }

    /** 新增社团 */
    @PostMapping("/clubs")
    public ClubView createClub(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestBody AdminClubRequest request) {
        return adminService.createClub(userId, request);
    }

    /** 修改社团：名称、简介、负责人 */
    @PutMapping("/clubs/{id}")
    public ClubView updateClub(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id,
            @RequestBody AdminClubRequest request) {
        return adminService.updateClub(userId, id, request);
    }
}
