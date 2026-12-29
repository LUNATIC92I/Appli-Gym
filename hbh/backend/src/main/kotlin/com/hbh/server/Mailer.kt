package com.hbh.server

import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Properties

interface Mailer { val configured: Boolean; suspend fun send(to: String, subject: String, body: String) }

object NoMail : Mailer { override val configured = false; override suspend fun send(to: String, subject: String, body: String) = unavailable() }

class SmtpMailer(private val c: Config.Smtp) : Mailer {
    override val configured = true
    private val session = Session.getInstance(
        Properties().apply { put("mail.smtp.host", c.host); put("mail.smtp.port", "${c.port}"); put("mail.smtp.auth", "true"); put("mail.smtp.starttls.enable", "true"); put("mail.smtp.starttls.required", "true"); put("mail.smtp.ssl.checkserveridentity", "true"); put("mail.smtp.connectiontimeout", "10000"); put("mail.smtp.timeout", "10000") },
        object : Authenticator() { override fun getPasswordAuthentication() = PasswordAuthentication(c.user, c.password) },
    )

    override suspend fun send(to: String, subject: String, body: String) = withContext(Dispatchers.IO) {
        Transport.send(MimeMessage(session).apply { setFrom(InternetAddress(c.from)); setRecipient(Message.RecipientType.TO, InternetAddress(to)); setSubject(subject, "UTF-8"); setText(body, "UTF-8") })
    }
}
