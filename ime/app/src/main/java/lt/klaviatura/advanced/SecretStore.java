package lt.klaviatura.advanced;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SecretStore {
  private static final String KEY_ALIAS = "gemini_api_key_aes";
  private static final String PREFS_NAME = "encrypted_credentials";
  private static final Map<String, CachedSecret> CACHE = new HashMap<>();
  private final SharedPreferences mPreferences;
  private final String mPrefsName;

  private static final class CachedSecret {
    final String encrypted;
    final String iv;
    final String plaintext;

    CachedSecret(String encrypted, String iv, String plaintext) {
      this.encrypted = encrypted;
      this.iv = iv;
      this.plaintext = plaintext;
    }
  }

  public SecretStore(@NonNull Context context) {
    this(context, "gemini");
  }

  public SecretStore(@NonNull Context context, @NonNull String provider) {
    mPrefsName = "gemini".equals(provider) ? PREFS_NAME : PREFS_NAME + "_" + provider;
    mPreferences = context.getSharedPreferences(mPrefsName, Context.MODE_PRIVATE);
  }

  public void save(@NonNull String value) throws Exception {
    final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
    final byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
    final String encodedValue = Base64.encodeToString(encrypted, Base64.NO_WRAP);
    final String encodedIv = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP);
    mPreferences
        .edit()
        .putString("value", encodedValue)
        .putString("iv", encodedIv)
        .apply();
    synchronized (CACHE) {
      CACHE.put(mPrefsName, new CachedSecret(encodedValue, encodedIv, value));
    }
  }

  @Nullable
  public String get() {
    try {
      final String encrypted = mPreferences.getString("value", null);
      final String iv = mPreferences.getString("iv", null);
      if (encrypted == null || iv == null) return null;
      synchronized (CACHE) {
        final CachedSecret cached = CACHE.get(mPrefsName);
        if (cached != null && encrypted.equals(cached.encrypted) && iv.equals(cached.iv)) {
          return cached.plaintext;
        }
      }
      final Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(
          Cipher.DECRYPT_MODE,
          getOrCreateKey(),
          new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
      final String plaintext = new String(
          cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), StandardCharsets.UTF_8);
      synchronized (CACHE) {
        CACHE.put(mPrefsName, new CachedSecret(encrypted, iv, plaintext));
      }
      return plaintext;
    } catch (Exception ignored) {
      return null;
    }
  }

  public boolean exists() {
    // Treat incomplete or undecryptable state as absent so callers can safely re-enter a key.
    return get() != null;
  }

  public void remove() {
    synchronized (CACHE) {
      CACHE.remove(mPrefsName);
    }
    mPreferences.edit().clear().apply();
  }

  @NonNull
  private static SecretKey getOrCreateKey() throws Exception {
    final KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
    keyStore.load(null);
    final SecretKey existing = (SecretKey) keyStore.getKey(KEY_ALIAS, null);
    if (existing != null) return existing;

    final KeyGenerator generator =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
    generator.init(
        new KeyGenParameterSpec.Builder(
                KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build());
    return generator.generateKey();
  }
}
