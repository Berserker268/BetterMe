package com.betterme.profile.service;

import com.betterme.social.service.SocialImageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;

@Service
public class ProfileImageService {
    private final SocialImageService images;
    public ProfileImageService(SocialImageService images) { this.images = images; }

    public byte[] prepare(MultipartFile file) {
        byte[] validated = images.prepare(file);
        if (validated == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a JPEG or PNG photo first.");
        try {
            BufferedImage original = ImageIO.read(new ByteArrayInputStream(validated));
            double scale = Math.min(1.0, 512.0 / Math.max(original.getWidth(), original.getHeight()));
            BufferedImage thumbnail = new BufferedImage(Math.max(1, (int) (original.getWidth() * scale)),
                    Math.max(1, (int) (original.getHeight() * scale)), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = thumbnail.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(original, 0, 0, thumbnail.getWidth(), thumbnail.getHeight(), null);
            } finally { graphics.dispose(); }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(thumbnail, "jpeg", output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not process this photo. Try another image.");
        }
    }
}
