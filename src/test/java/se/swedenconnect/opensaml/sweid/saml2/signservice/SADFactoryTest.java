/*
 * Copyright 2016-2026 Sweden Connect
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package se.swedenconnect.opensaml.sweid.saml2.signservice;

import java.math.BigInteger;
import java.nio.charset.Charset;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.opensaml.security.x509.BasicX509Credential;
import org.opensaml.security.x509.impl.KeyStoreX509CredentialAdapter;
import org.springframework.core.io.ClassPathResource;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.factories.DefaultJWSVerifierFactory;
import com.nimbusds.jose.proc.JWSVerifierFactory;
import com.nimbusds.jwt.SignedJWT;

import se.swedenconnect.opensaml.sweid.OpenSAMLTestBase;
import se.swedenconnect.opensaml.sweid.saml2.authn.LevelOfAssuranceUris;
import se.swedenconnect.opensaml.sweid.saml2.signservice.sap.SAD;
import se.swedenconnect.opensaml.sweid.saml2.signservice.SADParser.SADValidator;

/**
 * Testcases for building a SAD.
 *
 * @author Martin Lindström (martin.lindstrom@litsec.se)
 */
public class SADFactoryTest {

  private static final String IDP_ENTITYID = "https://idp.svelegtest.se/idp";

  @Test
  public void createSignedJwt() throws Exception {
    KeyStore keyStore = OpenSAMLTestBase.loadKeyStore(new ClassPathResource("Litsec_SAML_Signing.jks").getInputStream(), "secret", "JKS");
    KeyStoreX509CredentialAdapter credential = new KeyStoreX509CredentialAdapter(keyStore, "litsec_saml_signing", "secret".toCharArray());
    PublicKey publicKey = credential.getEntityCertificate().getPublicKey();

    SADFactory factory = new SADFactory("https://idp.svelegtest.se/idp", credential);

    // Create the SAD ...
    //
    SAD sad = factory.getBuilder()
        .subject("196302052383")
        .audience("http://www.example.com/sigservice")
        .inResponseTo("_a74a068d0548a919e503e5f9ef901851")
        .loa(LevelOfAssuranceUris.AUTHN_CONTEXT_URI_LOA3)
        .requestID("f6e7d061a23293b0053dc7b038a04dad")
        .numberOfDocuments(1)
        .buildSAD();

    // Create the signed JWT
    //
    String jwt = factory.createJwt(sad);

    // Decode
    //
    SignedJWT signedJwt = SignedJWT.parse(jwt);

    String payload = signedJwt.getPayload().toBase64URL().toString();
    SAD sad2 = SAD.fromJson(new String(Base64.getUrlDecoder().decode(payload), Charset.forName("UTF-8")));

    // Make sure the decode SAD is the same.
    Assertions.assertEquals(sad, sad2);

    // Verify signature ...
    //
    JWSVerifierFactory verifierFactory = new DefaultJWSVerifierFactory();
    JWSVerifier verifier = verifierFactory.createJWSVerifier(signedJwt.getHeader(), publicKey);

    Assertions.assertTrue(verifier.verify(signedJwt.getHeader(), signedJwt.getSigningInput(), signedJwt.getSignature()));
  }


  @Test
  public void createSignedJwtWithEcKeys() throws Exception {
    final String[][] curves = {
        { "secp256r1", "ES256" }, { "secp384r1", "ES384" }, { "secp521r1", "ES512" } };

    for (final String[] c : curves) {
      final BasicX509Credential credential = createCredential("EC", new ECGenParameterSpec(c[0]), "SHA256withECDSA");
      final SADFactory factory = new SADFactory(IDP_ENTITYID, credential);

      final String jwt = factory.createJwt(buildSAD(factory));

      Assertions.assertEquals(JWSAlgorithm.parse(c[1]), SignedJWT.parse(jwt).getHeader().getAlgorithm());
      final SADValidator validator = SADParser.getValidator(credential.getEntityCertificate());
      Assertions.assertDoesNotThrow(() -> validator.verifyJwtSignature(jwt, IDP_ENTITYID));
    }
  }

  @Test
  public void setJwtSigningAlgorithmForRsaKey() throws Exception {
    final BasicX509Credential credential = createCredential("RSA", null, "SHA256withRSA");
    final SADFactory factory = new SADFactory(IDP_ENTITYID, credential);

    factory.setJwtSigningAlgorithm(JWSAlgorithm.PS256.getName());
    final String jwt = factory.createJwt(buildSAD(factory));
    Assertions.assertEquals(JWSAlgorithm.PS256, SignedJWT.parse(jwt).getHeader().getAlgorithm());
    final SADValidator validator = SADParser.getValidator(credential.getEntityCertificate());
    Assertions.assertDoesNotThrow(() -> validator.verifyJwtSignature(jwt, IDP_ENTITYID));

    Assertions.assertThrows(IllegalArgumentException.class,
        () -> factory.setJwtSigningAlgorithm(JWSAlgorithm.ES256.getName()));
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> factory.setJwtSigningAlgorithm(JWSAlgorithm.HS256.getName()));
  }

  @Test
  public void setJwtSigningAlgorithmForEcKey() throws Exception {
    final SADFactory factory = new SADFactory(IDP_ENTITYID,
        createCredential("EC", new ECGenParameterSpec("secp256r1"), "SHA256withECDSA"));

    factory.setJwtSigningAlgorithm(JWSAlgorithm.ES256.getName());
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> factory.setJwtSigningAlgorithm(JWSAlgorithm.ES384.getName()));
    Assertions.assertThrows(IllegalArgumentException.class,
        () -> factory.setJwtSigningAlgorithm(JWSAlgorithm.RS256.getName()));
  }

  @Test
  public void unsupportedCredentials() throws Exception {
    // Not RSA or EC
    final BasicX509Credential ed25519 = createCredential("Ed25519", null, "Ed25519");
    Assertions.assertThrows(IllegalArgumentException.class, () -> new SADFactory(IDP_ENTITYID, ed25519));

    // EC curve that is not P-256, P-384 or P-521
    final BasicX509Credential secp256k1 =
        createCredential("EC", new ECGenParameterSpec("secp256k1"), "SHA256withECDSA");
    Assertions.assertThrows(IllegalArgumentException.class, () -> new SADFactory(IDP_ENTITYID, secp256k1));

    // No private key
    final BasicX509Credential noPrivateKey =
        new BasicX509Credential(createCredential("RSA", null, "SHA256withRSA").getEntityCertificate());
    Assertions.assertThrows(IllegalArgumentException.class, () -> new SADFactory(IDP_ENTITYID, noPrivateKey));
  }

  private static SAD buildSAD(final SADFactory factory) {
    return factory.getBuilder()
        .subject("196302052383")
        .audience("http://www.example.com/sigservice")
        .inResponseTo("_a74a068d0548a919e503e5f9ef901851")
        .loa(LevelOfAssuranceUris.AUTHN_CONTEXT_URI_LOA3)
        .requestID("f6e7d061a23293b0053dc7b038a04dad")
        .numberOfDocuments(1)
        .buildSAD();
  }

  private static BasicX509Credential createCredential(final String keyAlgorithm,
      final ECGenParameterSpec ecSpec, final String certSignatureAlgorithm) throws Exception {
    final BouncyCastleProvider provider = new BouncyCastleProvider();
    final KeyPairGenerator generator = KeyPairGenerator.getInstance(keyAlgorithm, provider);
    if (ecSpec != null) {
      generator.initialize(ecSpec);
    }
    final KeyPair keyPair = generator.generateKeyPair();

    final X500Name name = new X500Name("CN=Test IdP");
    final Instant now = Instant.now();
    final JcaX509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(name, BigInteger.ONE,
        Date.from(now), Date.from(now.plus(1, ChronoUnit.DAYS)), name, keyPair.getPublic());
    final X509Certificate certificate = new JcaX509CertificateConverter().setProvider(provider)
        .getCertificate(builder.build(
            new JcaContentSignerBuilder(certSignatureAlgorithm).setProvider(provider).build(keyPair.getPrivate())));

    return new BasicX509Credential(certificate, keyPair.getPrivate());
  }

}
