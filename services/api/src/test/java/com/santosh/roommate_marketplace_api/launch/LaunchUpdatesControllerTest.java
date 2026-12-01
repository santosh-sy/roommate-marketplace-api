package com.santosh.roommate_marketplace_api.launch;

import com.santosh.roommate_marketplace_api.auth.email.service.EmailSenderService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class LaunchUpdatesControllerTest {
    @Test void signupNormalizesEmailAndGeneratesToken() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var controller = new LaunchUpdatesController(jdbc, mock(EmailSenderService.class), "https://api.example.com");
        controller.subscribe(new LaunchUpdatesController.Signup("  Student@Example.COM  "));
        verify(jdbc).update(contains("ON CONFLICT"), eq("student@example.com"), any(UUID.class));
    }
    @Test void unsubscribeRequiresAnExplicitPost() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var controller = new LaunchUpdatesController(jdbc, mock(EmailSenderService.class), "https://api.example.com");
        UUID token = UUID.randomUUID();
        assertTrue(controller.unsubscribePage(token).contains("method=\"post\""));
        verifyNoInteractions(jdbc);
        controller.unsubscribe(token);
        verify(jdbc).update(contains("unsubscribed_at = CURRENT_TIMESTAMP"), eq(token));
    }
}
