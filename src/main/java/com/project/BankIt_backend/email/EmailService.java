package com.project.BankIt_backend.email;

import com.project.BankIt_backend.common.exception.EmailSendingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender javaMailSender;

    @Value("${application.mail-from}")
    private String sender;


    public void sendMailForOtp(String recipient, String otp) {

        try {

            SimpleMailMessage mailMessage = new SimpleMailMessage();

            mailMessage.setFrom(sender);
            mailMessage.setTo(recipient);
            mailMessage.setSubject("BankIt Password Reset OTP");

            mailMessage.setText(
                    """
                    Hello,
    
                    We received a request to reset your BankIt password.
    
                    Your One-Time Password (OTP) is: %s
    
                    This OTP is valid for 5 minutes.
    
                    Do not share this OTP with anyone. BankIt will never ask for your OTP.
    
                    If you did not request a password reset, simply ignore this email.
    
                    Thank you,
    
                    BankIt Security Team
                    """.formatted(otp)
            );

            javaMailSender.send(mailMessage);

        } catch (MailException ex) {
            log.error("Failed to send OTP email", ex);

            throw new EmailSendingException(
                    "Unable to send OTP email."
            );
        }
    }



}
