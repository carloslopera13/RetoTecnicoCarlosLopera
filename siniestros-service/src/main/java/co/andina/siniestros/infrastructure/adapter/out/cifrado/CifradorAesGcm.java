package co.andina.siniestros.infrastructure.adapter.out.cifrado;

import co.andina.siniestros.application.port.out.CifradorDatosSensibles;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

public class CifradorAesGcm implements CifradorDatosSensibles {

    private static final String TRANSFORMACION = "AES/GCM/NoPadding";
    private static final String ALGORITMO = "AES";
    private static final int BYTES_CLAVE = 32;
    private static final int BYTES_IV = 12;
    private static final int BITS_TAG = 128;
    private static final String MENSAJE_CLAVE_INVALIDA =
            "La clave de cifrado (SINIESTROS_CLAVE_CIFRADO) debe ser Base64 de exactamente 32 bytes";

    private final SecretKey clave;
    private final SecureRandom aleatorio = new SecureRandom();

    public CifradorAesGcm(String claveBase64) {
        this.clave = new SecretKeySpec(decodificarClave(claveBase64), ALGORITMO);
    }

    private static byte[] decodificarClave(String claveBase64) {
        byte[] bytes = decodificarBase64(claveBase64);
        if (bytes.length != BYTES_CLAVE) {
            throw new IllegalStateException(MENSAJE_CLAVE_INVALIDA);
        }
        return bytes;
    }

    private static byte[] decodificarBase64(String claveBase64) {
        if (claveBase64 == null) {
            throw new IllegalStateException(MENSAJE_CLAVE_INVALIDA);
        }
        try {
            return Base64.getDecoder().decode(claveBase64.trim());
        } catch (IllegalArgumentException error) {
            throw new IllegalStateException(MENSAJE_CLAVE_INVALIDA, error);
        }
    }

    @Override
    public String cifrar(String textoPlano) {
        byte[] iv = new byte[BYTES_IV];
        aleatorio.nextBytes(iv);
        try {
            Cipher cifrador = Cipher.getInstance(TRANSFORMACION);
            cifrador.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(BITS_TAG, iv));
            byte[] cifrado = cifrador.doFinal(textoPlano.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + cifrado.length)
                    .put(iv).put(cifrado).array());
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("No fue posible cifrar el dato", error);
        }
    }

    @Override
    public String descifrar(String textoCifrado) {
        try {
            byte[] contenido = Base64.getDecoder().decode(textoCifrado);
            Cipher descifrador = Cipher.getInstance(TRANSFORMACION);
            descifrador.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(BITS_TAG, contenido, 0, BYTES_IV));
            byte[] plano = descifrador.doFinal(contenido, BYTES_IV, contenido.length - BYTES_IV);
            return new String(plano, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException error) {
            throw new IllegalStateException("No fue posible descifrar el dato", error);
        }
    }
}
