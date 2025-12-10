package com.example.shopapp.services.Email;

import com.example.shopapp.models.User;

public interface IEmailService {
    void sendVerificationEmail(User user, String token);
}
