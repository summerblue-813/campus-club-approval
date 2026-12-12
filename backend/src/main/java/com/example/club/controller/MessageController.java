package com.example.club.controller;

import com.example.club.entity.Message;
import com.example.club.service.MessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    /** 最近 50 条消息（含已读/未读） */
    @GetMapping
    public List<Message> list(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return messageService.recent(userId);
    }

    /** 未读数量，前端刷新页面或切换路由时调用 */
    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return Map.of("count", messageService.unreadCount(userId));
    }

    /** 标记单条已读 */
    @PostMapping("/{id}/read")
    public Map<String, Object> read(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @PathVariable Long id) {
        messageService.markRead(userId, id);
        return Map.of("success", true);
    }

    /** 全部已读 */
    @PostMapping("/read-all")
    public Map<String, Object> readAll(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        messageService.markAllRead(userId);
        return Map.of("success", true);
    }
}
