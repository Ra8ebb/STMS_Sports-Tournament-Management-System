package com.stms.control.account;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.Views;
import com.stms.model.user.User;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * NotificationController (AccountControl component): the user's in-app notification inbox
 * (User R7 – receive, keep and mark notifications as read). No email or SMS channel exists.
 */
@RestController
@RequestMapping("/api/notifications")
@Transactional
public class NotificationController {

    private final CurrentUser currentUser;

    public NotificationController(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    public record Inbox(int unread, List<Views.NotificationView> notifications) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Inbox inbox() {
        User user = currentUser.get();
        return new Inbox(user.getUnreadNotifications(), Views.notifications(user));
    }

    @PostMapping("/read")
    public Inbox markRead() {
        User user = currentUser.get();
        user.markNotificationsRead();
        return new Inbox(0, Views.notifications(user));
    }
}
