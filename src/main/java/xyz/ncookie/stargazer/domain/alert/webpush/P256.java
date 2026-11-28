package xyz.ncookie.stargazer.domain.alert.webpush;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;

/**
 * Web Push가 쓰는 P-256 키를 바이트와 JDK 키 사이에서 바꾼다.
 * 공개키는 압축하지 않은 점(0x04 || x || y, 65바이트)이고 비밀키는 32바이트 스칼라다(RFC 8291 3.1절, RFC 8292 3.2절).
 */
public final class P256 {

	public static final int PUBLIC_KEY_LENGTH = 65;
	private static final int COORDINATE_LENGTH = 32;
	private static final ECParameterSpec PARAMS = params();

	private P256() {
	}

	public static ECParameterSpec params() {
		if (PARAMS != null) {
			return PARAMS;
		}
		try {
			AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
			parameters.init(new ECGenParameterSpec("secp256r1"));
			return parameters.getParameterSpec(ECParameterSpec.class);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("P-256 곡선을 쓸 수 없습니다", e);
		}
	}

	/** @throws IllegalArgumentException 65바이트의 압축하지 않은 점이 아니거나 곡선 위의 점이 아니면 */
	public static ECPublicKey publicKey(byte[] uncompressed) {
		if (uncompressed == null || uncompressed.length != PUBLIC_KEY_LENGTH || uncompressed[0] != 0x04) {
			throw new IllegalArgumentException("P-256 공개키는 0x04로 시작하는 65바이트여야 합니다");
		}
		BigInteger x = new BigInteger(1, Arrays.copyOfRange(uncompressed, 1, 1 + COORDINATE_LENGTH));
		BigInteger y = new BigInteger(1, Arrays.copyOfRange(uncompressed, 1 + COORDINATE_LENGTH, PUBLIC_KEY_LENGTH));
		if (!isOnCurve(x, y)) {
			throw new IllegalArgumentException("P-256 곡선 위의 점이 아닙니다");
		}
		try {
			return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), PARAMS));
		} catch (GeneralSecurityException e) {
			throw new IllegalArgumentException("P-256 공개키를 만들 수 없습니다", e);
		}
	}

	public static ECPrivateKey privateKey(byte[] scalar) {
		if (scalar == null || scalar.length != COORDINATE_LENGTH) {
			throw new IllegalArgumentException("P-256 비밀키는 32바이트여야 합니다");
		}
		try {
			return (ECPrivateKey) KeyFactory.getInstance("EC")
				.generatePrivate(new ECPrivateKeySpec(new BigInteger(1, scalar), PARAMS));
		} catch (GeneralSecurityException e) {
			throw new IllegalArgumentException("P-256 비밀키를 만들 수 없습니다", e);
		}
	}

	public static byte[] uncompressed(ECPublicKey key) {
		byte[] out = new byte[PUBLIC_KEY_LENGTH];
		out[0] = 0x04;
		copyFixed(key.getW().getAffineX(), out, 1);
		copyFixed(key.getW().getAffineY(), out, 1 + COORDINATE_LENGTH);
		return out;
	}

	/** y² = x³ + ax + b (mod p) */
	private static boolean isOnCurve(BigInteger x, BigInteger y) {
		BigInteger p = ((java.security.spec.ECFieldFp) PARAMS.getCurve().getField()).getP();
		if (x.signum() < 0 || x.compareTo(p) >= 0 || y.signum() < 0 || y.compareTo(p) >= 0) {
			return false;
		}
		BigInteger left = y.multiply(y).mod(p);
		BigInteger right = x.pow(3).add(PARAMS.getCurve().getA().multiply(x)).add(PARAMS.getCurve().getB()).mod(p);
		return left.equals(right);
	}

	private static void copyFixed(BigInteger value, byte[] out, int offset) {
		byte[] bytes = value.toByteArray();
		int start = Math.max(0, bytes.length - COORDINATE_LENGTH);
		int length = bytes.length - start;
		System.arraycopy(bytes, start, out, offset + COORDINATE_LENGTH - length, length);
	}
}
