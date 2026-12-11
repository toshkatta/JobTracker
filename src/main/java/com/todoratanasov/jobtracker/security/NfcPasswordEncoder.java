package com.todoratanasov.jobtracker.security;

import java.text.Normalizer;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Normalizes a password to Unicode NFC before hashing or checking it, so a password typed as "é" on one system and
 * as "e" plus a combining accent on another is the same password (NIST SP 800-63B Rev. 4, §3.1.1.2).
 */
public class NfcPasswordEncoder implements PasswordEncoder {

  private final PasswordEncoder delegate;

  public NfcPasswordEncoder(PasswordEncoder delegate) {
    this.delegate = delegate;
  }

  public static String normalize(CharSequence password) {
    return Normalizer.normalize(password, Normalizer.Form.NFC);
  }

  @Override
  public String encode(CharSequence rawPassword) {
    return delegate.encode(normalize(rawPassword));
  }

  @Override
  public boolean matches(CharSequence rawPassword, String encodedPassword) {
    return delegate.matches(normalize(rawPassword), encodedPassword);
  }

  @Override
  public boolean upgradeEncoding(String encodedPassword) {
    return delegate.upgradeEncoding(encodedPassword);
  }
}
