package com.zxdesigner.builder;

import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import java.io.File;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.Date;

/**
 * Pure Java in-process APK signer & verifier using official Google apksig + BouncyCastle.
 * Generates a fresh RSA-2048 self-signed debug certificate in memory/local storage —
 * ZERO keytool binary required, ZERO hardcoded private keys in source code!
 */
public final class InProcessSigner {
    private InProcessSigner() {}

    public static void signAndVerify(File alignedApk, File signedOutApk) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        PrivateKey privateKey = kp.getPrivate();

        long now = System.currentTimeMillis();
        Date notBefore = new Date(now - 86_400_000L);
        Date notAfter = new Date(now + 10L * 365 * 86_400_000L);
        X500Name subject = new X500Name("CN=ZX Designer Debug,O=ZXDesigner,C=IN");

        JcaX509v3CertificateBuilder certBuilder = new JcaX509v3CertificateBuilder(
                subject, BigInteger.valueOf(now), notBefore, notAfter, subject, kp.getPublic());
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(privateKey);
        X509CertificateHolder holder = certBuilder.build(signer);
        X509Certificate cert = new JcaX509CertificateConverter().getCertificate(holder);

        ApkSigner.SignerConfig signerConfig = new ApkSigner.SignerConfig.Builder(
                "zxdebug", privateKey, Collections.singletonList(cert)).build();

        ApkSigner apkSigner = new ApkSigner.Builder(Collections.singletonList(signerConfig))
                .setInputApk(alignedApk)
                .setOutputApk(signedOutApk)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .build();
        apkSigner.sign();

        ApkVerifier.Result vr = new ApkVerifier.Builder(signedOutApk).build().verify();
        if (!vr.isVerified()) {
            throw new IllegalStateException("APK signature verification failed: " + vr.getErrors());
        }
    }
}
