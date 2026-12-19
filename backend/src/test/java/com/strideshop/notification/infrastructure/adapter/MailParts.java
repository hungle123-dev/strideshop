package com.strideshop.notification.infrastructure.adapter;

import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;

/** Reads the HTML and plain-text parts of an email, however deep MimeMessageHelper nests them. */
public final class MailParts {

    private MailParts() {}

    public static String html(MimeMessage mail) throws Exception {
        return part(mail, "text/html");
    }

    public static String text(MimeMessage mail) throws Exception {
        return part(mail, "text/plain");
    }

    private static String part(Part part, String type) throws Exception {
        if (part.isMimeType(type)) {
            return (String) part.getContent();
        }
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String found = part(multipart.getBodyPart(i), type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
