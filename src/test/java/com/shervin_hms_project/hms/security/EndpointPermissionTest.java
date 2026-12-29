package com.shervin_hms_project.hms.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A new endpoint must state its permission. Only the endpoints listed here may go without one. */
@SpringBootTest
class EndpointPermissionTest {

    private static final Set<String> NO_PERMISSION_NEEDED = Set.of(
            "AuthController.login",
            "AuthController.logout",
            "CurrentUserController.changePassword",
            "CurrentUserController.get",
            "NotificationController.getMyNotifications",
            "NotificationController.getUnreadCount",
            "NotificationController.markAsRead",
            "NotificationController.markAllAsRead",
            "PublicBookingController.book",
            "PublicBookingController.getDays",
            "PublicBookingController.getDepartments",
            "PublicBookingController.getDoctors",
            "PublicBookingController.getSlots");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mapping;

    @Test
    void everyEndpointHasAPermissionRule() {
        List<String> unguarded = mapping.getHandlerMethods().values().stream()
                .filter(handler -> handler.getBeanType().getPackageName().startsWith("com.shervin_hms_project"))
                .filter(handler -> !AnnotatedElementUtils.hasAnnotation(handler.getMethod(), PreAuthorize.class)
                        && !AnnotatedElementUtils.hasAnnotation(handler.getBeanType(), PreAuthorize.class))
                .map(EndpointPermissionTest::name)
                .sorted()
                .toList();

        assertEquals(NO_PERMISSION_NEEDED.stream().sorted().toList(), unguarded);
    }

    private static String name(HandlerMethod handler) {
        return handler.getBeanType().getSimpleName() + "." + handler.getMethod().getName();
    }
}
