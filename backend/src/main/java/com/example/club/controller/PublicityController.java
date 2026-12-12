package com.example.club.controller;

import com.example.club.dto.CreateObjectionRequest;
import com.example.club.dto.PublicityView;
import com.example.club.entity.Objection;
import com.example.club.service.PublicityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公示与异议（公开侧）。公示列表不需要登录；提出异议需要登录（任意角色）。
 */
@RestController
@RequestMapping("/api/publicity")
public class PublicityController {

    private final PublicityService publicityService;

    public PublicityController(PublicityService publicityService) {
        this.publicityService = publicityService;
    }

    /** 公示列表：所有已通过的申请，任何人可看 */
    @GetMapping
    public List<PublicityView> list() {
        return publicityService.listPublicity();
    }

    /** 对公示中的申请提出异议 */
    @PostMapping("/{applicationId}/objections")
    public Objection create(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long applicationId,
            @RequestBody CreateObjectionRequest request) {
        return publicityService.submitObjection(userId, applicationId, request);
    }
}
