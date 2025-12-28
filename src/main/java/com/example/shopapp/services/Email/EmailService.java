package com.example.shopapp.services.Email;

import com.example.shopapp.models.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService implements IEmailService {
    private final JavaMailSender mailSender;

    @Value("${app.base-url}")
    private String baseUrl;

    public void sendVerificationEmail(User user, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(user.getEmail());
        message.setSubject("Xác thực tài khoản - Mã OTP");
        message.setText("Xin chào " + user.getFullName() + ",\n\n"
                + "Mã OTP để xác thực tài khoản của bạn là:\n\n"
                + "━━━━━━━━━━━━━━━━━━━━\n"
                + "     " + otp + "\n"
                + "━━━━━━━━━━━━━━━━━━━━\n\n"
                + "Mã OTP có hiệu lực trong 10 phút.\n"
                + "Vui lòng không chia sẻ mã này với bất kỳ ai.\n\n"
                + "Nếu bạn không yêu cầu mã này, vui lòng bỏ qua email này.");

        mailSender.send(message);
    }
}
