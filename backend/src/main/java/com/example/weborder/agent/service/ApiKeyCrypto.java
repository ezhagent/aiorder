package com.example.weborder.agent.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * AES-GCM encryption for provider API keys. The master key comes from the
 * AGENT_MASTER_KEY environment variable (mall.agent.master-key); without it a
 * fixed development key is used so the app still boots, with a loud warning.
 * Ciphertext format: base64(12-byte IV || GCM ciphertext+tag).
 */
@Slf4j
@Component
public class ApiKeyCrypto {

    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public ApiKeyCrypto(@Value("${mall.agent.master-key:}") String masterKey) {
        String material = masterKey;
        if (!StringUtils.hasText(material)) {
            log.warn("AGENT_MASTER_KEY is not set - using a development key. "
                    + "Set the environment variable in any real deployment.");
            material = "web-order-dev-only-master-key";
        }
        this.key = new SecretKeySpec(sha256(material), "AES");
    }

    public String encrypt(String plaintext) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("api key encryption failed", e);
        }
    }

    public String decrypt(String ciphertext) {
        try {
            byte[] in = Base64.getDecoder().decode(ciphertext);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key,
                    new GCMParameterSpec(TAG_BITS, in, 0, IV_LENGTH));
            byte[] plain = cipher.doFinal(in, IV_LENGTH, in.length - IV_LENGTH);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("api key decryption failed "
                    + "(was AGENT_MASTER_KEY changed?)", e);
        }
    }

    /** e.g. "sk-****abcd" — safe for admin UI display. */
    public String mask(String plaintext) {
        if (!StringUtils.hasText(plaintext)) {
            return "";
        }
        String tail = plaintext.length() >= 4
                ? plaintext.substring(plaintext.length() - 4) : plaintext;
        String head = plaintext.length() >= 8 ? plaintext.substring(0, 3) : "";
        return head + "****" + tail;
    }

    private static byte[] sha256(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
