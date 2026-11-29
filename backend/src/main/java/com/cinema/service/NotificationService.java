package com.cinema.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Sends booking confirmation / cancellation by email (SMTP) and SMS (Twilio).
 * Runs AFTER the booking transaction commits and in a background thread, so a slow or broken
 * mail/SMS provider can never fail or delay a booking. Each channel is skipped (and logged) if not configured.
 */
@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy 'at' hh:mm a");

    /** Plain data copied out of the entities inside the transaction (no lazy-loading later). */
    public record BookingEvent(String type, Long reservationId, String name, String email, String phone,
                               String movie, String theater, String hall, LocalDateTime start,
                               List<String> seats, BigDecimal total, String paymentRef) {}

    private final ObjectProvider<JavaMailSender> mail;
    private final String from;
    private final String twilioSid, twilioToken, twilioFrom, defaultCountryCode;

    public NotificationService(ObjectProvider<JavaMailSender> mail,
                               @Value("${app.notify.mail-from:}") String from,
                               @Value("${app.notify.twilio.account-sid:}") String twilioSid,
                               @Value("${app.notify.twilio.auth-token:}") String twilioToken,
                               @Value("${app.notify.twilio.from:}") String twilioFrom,
                               @Value("${app.notify.default-country-code:+91}") String defaultCountryCode) {
        this.mail = mail; this.from = from;
        this.twilioSid = twilioSid; this.twilioToken = twilioToken; this.twilioFrom = twilioFrom;
        this.defaultCountryCode = defaultCountryCode;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBooking(BookingEvent e) {
        boolean ok = e.type().equals("CONFIRMED");
        sendEmail(e, ok);
        sendSms(e, ok);
    }

    private void sendEmail(BookingEvent e, boolean ok) {
        JavaMailSender sender = mail.getIfAvailable();
        if (sender == null || from.isBlank()) { log.info("[email skipped - SMTP not configured] to={} booking #{}", e.email(), e.reservationId()); return; }
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from);
            m.setTo(e.email());
            m.setSubject(ok ? "Booking confirmed - " + e.movie() + " (#" + e.reservationId() + ")" : "Booking cancelled - " + e.movie() + " (#" + e.reservationId() + ")");
            m.setText(emailBody(e, ok));
            sender.send(m);
            log.info("Email sent to {} for booking #{}", e.email(), e.reservationId());
        } catch (Exception ex) {
            log.warn("Email to {} failed: {}", e.email(), ex.getMessage());
        }
    }

    private String emailBody(BookingEvent e, boolean ok) {
        return "Hi " + e.name() + ",\n\n"
                + (ok ? "Your booking is confirmed!" : "Your booking was cancelled and the amount will be refunded.") + "\n\n"
                + "Booking ID : #" + e.reservationId() + "\n"
                + "Movie      : " + e.movie() + "\n"
                + "Theater    : " + e.theater() + " - " + e.hall() + "\n"
                + "Show time  : " + e.start().format(WHEN) + "\n"
                + "Seats      : " + String.join(", ", e.seats()) + "\n"
                + "Amount     : Rs." + e.total() + "\n"
                + (e.paymentRef() != null ? "Payment ref: " + e.paymentRef() + "\n" : "")
                + "\nThank you for booking with CineBook.";
    }

    private void sendSms(BookingEvent e, boolean ok) {
        if (e.phone() == null || e.phone().isBlank()) { log.info("[sms skipped - user has no mobile number] booking #{}", e.reservationId()); return; }
        if (twilioSid.isBlank() || twilioToken.isBlank() || twilioFrom.isBlank()) { log.info("[sms skipped - Twilio not configured] to={} booking #{}", e.phone(), e.reservationId()); return; }
        String text = ok
                ? "CineBook: Booking #" + e.reservationId() + " confirmed. " + e.movie() + ", " + e.theater() + " " + e.hall()
                  + ", " + e.start().format(DateTimeFormatter.ofPattern("dd MMM hh:mm a")) + ", Seats " + String.join(",", e.seats()) + ", Rs." + e.total()
                : "CineBook: Booking #" + e.reservationId() + " for " + e.movie() + " cancelled. Refund of Rs." + e.total() + " initiated.";
        try {
            var form = new LinkedMultiValueMap<String, String>();
            form.add("To", normalize(e.phone()));
            form.add("From", twilioFrom);
            form.add("Body", text);
            RestClient.create().post()
                    .uri("https://api.twilio.com/2010-04-01/Accounts/" + twilioSid + "/Messages.json")
                    .headers(h -> h.setBasicAuth(twilioSid, twilioToken))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().toBodilessEntity();
            log.info("SMS sent to {} for booking #{}", e.phone(), e.reservationId());
        } catch (Exception ex) {
            log.warn("SMS to {} failed: {}", e.phone(), ex.getMessage());
        }
    }

    /** "98765 43210" -> "+919876543210"; numbers already starting with + are kept. */
    String normalize(String raw) {
        String digits = raw.replaceAll("[^0-9+]", "");
        if (digits.startsWith("+")) return digits;
        if (digits.startsWith("00")) return "+" + digits.substring(2);
        return defaultCountryCode + (digits.startsWith("0") ? digits.substring(1) : digits);
    }
}