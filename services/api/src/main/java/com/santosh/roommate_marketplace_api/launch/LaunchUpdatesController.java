package com.santosh.roommate_marketplace_api.launch;

import com.santosh.roommate_marketplace_api.auth.email.service.EmailSenderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.UUID;

@RestController
public class LaunchUpdatesController {
    private final JdbcTemplate jdbc;
    private final EmailSenderService mail;
    private final String apiBase;

    public LaunchUpdatesController(JdbcTemplate jdbc, EmailSenderService mail,
            @Value("${app.base-url:http://localhost:8080}") String apiBase) {
        this.jdbc = jdbc;
        this.mail = mail;
        this.apiBase = apiBase.replaceAll("/+$", "");
    }

    public record Signup(@NotBlank @Email @Size(max = 254) String email) {}
    public record Campaign(@NotBlank @Size(max = 150) String subject,
                           @NotBlank @Size(max = 10000) String message) {}
    public record DeliveryResult(int sent, int failed) {}

    @PostMapping("/api/launch-updates/subscribe")
    public void subscribe(@Valid @RequestBody Signup signup) {
        String email = signup.email().trim().toLowerCase(Locale.ROOT);
        jdbc.update("INSERT INTO launch_subscribers (email, unsubscribe_token) VALUES (?, ?) " +
                "ON CONFLICT (email) DO UPDATE SET unsubscribe_token = EXCLUDED.unsubscribe_token, " +
                "subscribed_at = CURRENT_TIMESTAMP, unsubscribed_at = NULL WHERE launch_subscribers.unsubscribed_at IS NOT NULL",
                email, UUID.randomUUID());
    }

    @GetMapping(value = "/api/launch-updates/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    public String unsubscribePage(@RequestParam UUID token) {
        return "<!doctype html><html lang=\"en\"><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>Unsubscribe from Cribby</title></head>" +
                "<body><main><h1>Unsubscribe from Cribby updates</h1><p>Confirm to stop receiving beta and launch announcements.</p>" +
                "<form method=\"post\"><input type=\"hidden\" name=\"token\" value=\"" + token + "\"><button type=\"submit\">Unsubscribe</button></form></main></body></html>";
    }

    @PostMapping(value = "/api/launch-updates/unsubscribe", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.TEXT_HTML_VALUE)
    public String unsubscribe(@RequestParam UUID token) {
        jdbc.update("UPDATE launch_subscribers SET unsubscribed_at = CURRENT_TIMESTAMP WHERE unsubscribe_token = ? AND unsubscribed_at IS NULL", token);
        return "<!doctype html><html lang=\"en\"><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>Unsubscribed</title></head><body><main><h1>You've been unsubscribed</h1><p>You will no longer receive Cribby launch updates.</p></main></body></html>";
    }

    // Explicit admin action; never sends automatically. Each recipient gets a private email.
    @PostMapping("/api/admin/launch-updates/send")
    public DeliveryResult send(@Valid @RequestBody Campaign campaign) {
        var subscribers = jdbc.query("SELECT email, unsubscribe_token FROM launch_subscribers WHERE unsubscribed_at IS NULL ORDER BY subscribed_at",
                (rs, row) -> new Subscriber(rs.getString(1), rs.getObject(2, UUID.class)));
        int sent = 0, failed = 0;
        for (Subscriber subscriber : subscribers) {
            try {
                Integer active = jdbc.queryForObject("SELECT COUNT(*) FROM launch_subscribers WHERE email = ? AND unsubscribe_token = ? AND unsubscribed_at IS NULL", Integer.class, subscriber.email(), subscriber.token());
                if (active == null || active == 0) continue;
                mail.sendPlainTextEmail(subscriber.email(), campaign.subject(), campaign.message() +
                        "\n\nYou subscribed to Cribby beta and launch updates. Unsubscribe: " + apiBase + "/api/launch-updates/unsubscribe?token=" + subscriber.token());
                sent++;
            } catch (org.springframework.mail.MailException ex) {
                failed++;
            }
        }
        return new DeliveryResult(sent, failed);
    }
    private record Subscriber(String email, UUID token) {}
}
