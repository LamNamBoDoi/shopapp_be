package com.example.shopapp.services.Email;

import com.example.shopapp.models.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService implements IEmailService{
    private final JavaMailSender mailSender;

    @Value("${app.base-url}")
    private String baseUrl;

    public void sendVerificationEmail(User user, String token) {
        String verificationLink = baseUrl + "/users/verify?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(user.getEmail());
        message.setSubject("Xác thực tài khoản");
        message.setText("Xin chào " + user.getFullName() + ",\n\n"
                + "Vui lòng click vào link sau để xác thực tài khoản:\n"
                + verificationLink + "\n\n"
                + "Link có hiệu lực trong 24 giờ.");

        mailSender.send(message);
    }
}
