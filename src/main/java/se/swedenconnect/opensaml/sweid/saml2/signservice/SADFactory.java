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

import java.io.IOException;
import java.security.PublicKey;
import java.security.SignatureException;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.apache.commons.lang3.RandomStringUtils;
import org.opensaml.security.x509.X509Credential;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.util.Base64URL;

import se.swedenconnect.opensaml.sweid.saml2.attribute.AttributeConstants;
import se.swedenconnect.opensaml.sweid.saml2.signservice.sap.SAD;
import se.swedenconnect.opensaml.sweid.saml2.signservice.sap.SADVersion;

/**
 * A bean for building a {@code SAD} object and a signed JWT holding the SAD.
 *
 * @author Martin Lindström (martin@idsec.se)
 */
public class SADFactory {

  /** The default validity time for a SAD (five minutes). */
  public static final int DEFAULT_VALIDITY_TIME = 300;

  /**
   * The default attribute name for the user ID ({@value AttributeConstants#ATTRIBUTE_NAME_PERSONAL_IDENTITY_NUMBER}).
   */
  @Nonnull
  public static final String DEFAULT_USER_ID_ATTRIBUTE_NAME =
      AttributeConstants.ATTRIBUTE_NAME_PERSONAL_IDENTITY_NUMBER;

  /** The default size for generated JWT identifiers (24) */
  public static final int DEFAULT_JWT_ID_SIZE = 24;

  /**
   * The name of the default JWT signature algorithm for RSA keys (RS256). For EC keys, the default algorithm is given
   * by the curve of the key.
   */
  @Nonnull
  public static final String DEFAULT_JWT_SIGNING_ALGORITHM = JWSAlgorithm.RS256.getName();

  /** The supported EC curves, and the JWT signature algorithm that goes with each curve (RFC 7518, Section 3.4). */
  private static final Map<Curve, JWSAlgorithm> EC_ALGORITHMS = Map.of(
      Curve.P_256, JWSAlgorithm.ES256,
      Curve.P_384, JWSAlgorithm.ES384,
      Curve.P_521, JWSAlgorithm.ES512);

  /** The entityID of the issuing IdP. */
  private String idpEntityID;

  /** The IdP signature credential. */
  private X509Credential signingCredential;

  /** The validity time for a SAD. Defaults to {@link #DEFAULT_VALIDITY_TIME}. */
  private int validityTime = DEFAULT_VALIDITY_TIME;

  /** The attribute name for the attribute holding the user ID. Defaults to {@link #DEFAULT_USER_ID_ATTRIBUTE_NAME}. */
  private String userIdAttributeName = DEFAULT_USER_ID_ATTRIBUTE_NAME;

  /** The size of generated JWT identifiers. The default is {@link #DEFAULT_JWT_ID_SIZE}. */
  private int jwtIdSize = DEFAULT_JWT_ID_SIZE;

  /** The curve of the signing key if it is an EC key, and null if it is an RSA key. */
  private final Curve curve;

  /** The JWT signature algorithm. The default is given by the type of the signing key. */
  private String jwtSigningAlgorithm;

  /**
   * Constructor.
   * <p>
   * The signing credential must hold an RSA key, or an EC key on one of the curves P-256, P-384 or P-521. The JWT
   * signature algorithm is set to {@link #DEFAULT_JWT_SIGNING_ALGORITHM} for an RSA key, and to ES256, ES384 or ES512
   * for an EC key, depending on its curve.
   * </p>
   *
   * @param idpEntityID the entityID of the issuing IdP
   * @param signingCredential the IdP signature credential
   * @throws IllegalArgumentException if the credential has no private key, or its key cannot be used to sign a SAD
   */
  public SADFactory(@Nonnull final String idpEntityID, @Nonnull final X509Credential signingCredential) {
    this.idpEntityID = idpEntityID;
    this.signingCredential = signingCredential;

    if (signingCredential.getPrivateKey() == null) {
      throw new IllegalArgumentException("The signing credential has no private key");
    }
    final PublicKey publicKey = signingCredential.getPublicKey();
    if (publicKey instanceof RSAPublicKey) {
      this.curve = null;
      this.jwtSigningAlgorithm = DEFAULT_JWT_SIGNING_ALGORITHM;
    }
    else if (publicKey instanceof final ECPublicKey ecPublicKey) {
      this.curve = Curve.forECParameterSpec(ecPublicKey.getParams());
      if (this.curve == null || !EC_ALGORITHMS.containsKey(this.curve)) {
        throw new IllegalArgumentException(
            "The EC key of the signing credential is not on one of the supported curves P-256, P-384 or P-521");
      }
      this.jwtSigningAlgorithm = EC_ALGORITHMS.get(this.curve).getName();
    }
    else {
      throw new IllegalArgumentException(String.format(
          "The signing credential holds a key of type %s - only RSA and EC keys are supported",
          publicKey != null ? publicKey.getAlgorithm() : "null"));
    }
  }

  /**
   * Returns a builder that allows building a SAD using a cascading builder pattern.
   *
   * @return a SAD builder
   */
  @Nonnull
  public SADBuilder getBuilder() {
    return new SADBuilder(this);
  }

  /**
   * Returns a builder that allows building a SAD using a cascading builder pattern. The builder returned has been
   * configured with the supplied {@code userIdAttributeName} instead of the attribute name that was configured for the
   * factory ({@link #setUserIdAttributeName(String)}).
   *
   * @param userIdAttributeName the user id attribute name
   * @return a SAD builder
   */
  @Nonnull
  public SADBuilder getBuilder(@Nullable final String userIdAttributeName) {
    if (userIdAttributeName == null) {
      return getBuilder();
    }
    else {
      return new SADBuilder(this, userIdAttributeName);
    }
  }

  /**
   * Given a SAD, the method builds a JWT and signs it using the configured key.
   *
   * @param sad the SAD to include in the JWT
   * @return a signed JWT (encoded)
   * @throws IOException for JSON processing errors
   * @throws SignatureException for JWT signature errors
   * @see SADBuilder#buildJwt()
   */
  @Nonnull
  public String createJwt(@Nonnull final SAD sad) throws IOException, SignatureException {

    final String encodedSad = Base64.getUrlEncoder().withoutPadding().encodeToString(sad.toJsonBytes());

    // Create JWT and sign ...
    //
    try {
      final JWSHeader header =
          new JWSHeader.Builder(new JWSAlgorithm(this.jwtSigningAlgorithm)).type(JOSEObjectType.JWT).build();
      final JWSObject signedJwt = new JWSObject(header, new Payload(new Base64URL(encodedSad)));
      final JWSSigner signer = this.curve == null
          ? new RSASSASigner(this.signingCredential.getPrivateKey())
          : new ECDSASigner(this.signingCredential.getPrivateKey(), this.curve);
      signedJwt.sign(signer);

      return signedJwt.serialize();
    }
    catch (final JOSEException e) {
      throw new SignatureException("Failed to sign JWT", e);
    }
  }

  /**
   * Assigns the validity time for a SAD object (in seconds). The default is {@link #DEFAULT_VALIDITY_TIME}.
   *
   * @param seconds validity time in seconds
   */
  public void setValidityTime(final int seconds) {
    if (seconds < 1) {
      throw new IllegalArgumentException("seconds must be a positive integer");
    }
    this.validityTime = seconds;
  }

  /**
   * Assigns the attribute name for the attribute holding the user ID. Defaults to
   * {@link #DEFAULT_USER_ID_ATTRIBUTE_NAME}.
   *
   * @param userIdAttributeName attribute name (URI)
   */
  public void setUserIdAttributeName(@Nonnull final String userIdAttributeName) {
    if (userIdAttributeName == null || userIdAttributeName.isEmpty()) {
      throw new IllegalArgumentException("userIdAttributeName must not be null or empty");
    }
    this.userIdAttributeName = userIdAttributeName;
  }

  /**
   * Assigns the size of generated JWT identifiers. The default is {@link #DEFAULT_JWT_ID_SIZE}.
   *
   * @param jwtIdSize the size
   */
  public void setJwtIdSize(final int jwtIdSize) {
    if (jwtIdSize < 12) {
      throw new IllegalArgumentException("The jwtIdSize must be at least 12 characters");
    }
    this.jwtIdSize = jwtIdSize;
  }

  /**
   * Assigns the JWT signature algorithm. The algorithm must fit the signing key. For an RSA key, this is one of RS256,
   * RS384, RS512, PS256, PS384 and PS512, and the default is {@link #DEFAULT_JWT_SIGNING_ALGORITHM}. For an EC key,
   * only the algorithm that goes with the curve of the key can be used (ES256 for P-256, ES384 for P-384 and ES512 for
   * P-521), and this is also the default.
   *
   * @param jwtSigningAlgorithm JWT algorithm name
   * @throws IllegalArgumentException if the algorithm does not fit the signing key
   */
  public void setJwtSigningAlgorithm(@Nonnull final String jwtSigningAlgorithm) {
    if (jwtSigningAlgorithm == null) {
      throw new IllegalArgumentException("jwtSigningAlgorithm must not be null");
    }
    final JWSAlgorithm algorithm = JWSAlgorithm.parse(jwtSigningAlgorithm);
    final boolean fits = this.curve == null
        ? RSASSASigner.SUPPORTED_ALGORITHMS.contains(algorithm)
        : EC_ALGORITHMS.get(this.curve).equals(algorithm);
    if (!fits) {
      throw new IllegalArgumentException(String.format(
          "The JWT signature algorithm %s cannot be used with the %s key of the signing credential",
          jwtSigningAlgorithm, this.curve == null ? "RSA" : "EC " + this.curve.getName()));
    }
    this.jwtSigningAlgorithm = jwtSigningAlgorithm;
  }

  /**
   * A builder for creating a SAD and a signed SAD JWT.
   *
   * @author Martin Lindström (martin@idsec.se)
   */
  public static class SADBuilder {

    /** Reference to the actual factory. */
    private final SADFactory sadFactory;

    /** The SAD object being built. */
    private SAD sad;

    /**
     * Constructor.
     *
     * @param sadFactory the SAD factory
     */
    SADBuilder(@Nonnull final SADFactory sadFactory) {
      this.sadFactory = sadFactory;
      this.sad = new SAD();
      this.sad.setIssuer(sadFactory.idpEntityID);
      this.sad.setSeElnSadext(new SAD.Extension());
      this.sad.getSeElnSadext().setAttributeName(sadFactory.userIdAttributeName);
    }

    /**
     * Constructor.
     *
     * @param sadFactory the SAD factory
     * @param userIdAttributeName the attribute name holding the user id
     */
    SADBuilder(@Nonnull final SADFactory sadFactory, @Nonnull final String userIdAttributeName) {
      this.sadFactory = sadFactory;
      this.sad = new SAD();
      this.sad.setIssuer(sadFactory.idpEntityID);
      this.sad.setSeElnSadext(new SAD.Extension());
      this.sad.getSeElnSadext().setAttributeName(userIdAttributeName);
    }

    /**
     * Builds a SAD.
     *
     * @return the SAD
     */
    @Nonnull
    public SAD buildSAD() {

      if (this.sad.getJwtId() == null) {
        this.sad.setJwtId(RandomStringUtils.random(this.sadFactory.jwtIdSize, true, true));
      }

      this.sad.setIssuedAtSeconds(Instant.now().getEpochSecond());
      this.sad.setExpirySeconds(this.sad.getIssuedAtSeconds() + this.sadFactory.validityTime);

      if (this.sad.getSeElnSadext().getVersion() == null) {
        this.sad.getSeElnSadext().setVersion(SADVersion.VERSION_10.toString());
      }

      return this.sad;
    }

    /**
     * Builds a SAD, creates a JWT, signs it and returns its serialization.
     *
     * @return serialized JWT
     * @throws IOException for JSON processing errors
     * @throws SignatureException for signature errors
     */
    @Nonnull
    public String buildJwt() throws IOException, SignatureException {
      return this.sadFactory.createJwt(this.buildSAD());
    }

    /**
     * Assigns the attribute value of the signer's unique identifier attribute.
     *
     * @param subject the user ID
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder subject(@Nullable final String subject) {
      this.sad.setSubject(subject);
      return this;
    }

    /**
     * Assigns the entityID of the Signature Service which is the recipient of this SAD.
     *
     * @param audience the entityID of the recipient
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder audience(@Nullable final String audience) {
      this.sad.setAudience(audience);
      return this;
    }

    /**
     * Assigns the unique identifier of this JWT.
     *
     * @param jwtId JWT ID
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder jwtId(@Nullable final String jwtId) {
      this.sad.setJwtId(jwtId);
      return this;
    }

    /**
     * Assigns the version of the SAD claim.
     *
     * @param version the version
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder version(@Nonnull final SADVersion version) {
      this.sad.getSeElnSadext().setVersion(version.toString());
      return this;
    }

    /**
     * Assigns the ID of the {@code SADRequest} message that requested this SAD.
     *
     * @param irt ID of corresponding SADRequest
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder inResponseTo(@Nullable final String irt) {
      this.sad.getSeElnSadext().setInResponseTo(irt);
      return this;
    }

    /**
     * Assigns the URI identifier of the level of assurance (LoA) used to authenticate the signer.
     *
     * @param loa LoA URI
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder loa(@Nullable final String loa) {
      this.sad.getSeElnSadext().setLoa(loa);
      return this;
    }

    /**
     * Assigns the ID of the Sign Request associated with this SAD.
     *
     * @param requestID SignRequest ID
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder requestID(@Nullable final String requestID) {
      this.sad.getSeElnSadext().setRequestID(requestID);
      return this;
    }

    /**
     * Assigns the number of documents to be signed in the associated sign request.
     *
     * @param docs the number of documents to be signed
     * @return the SAD builder
     */
    @Nonnull
    public SADBuilder numberOfDocuments(final int docs) {
      this.sad.getSeElnSadext().setNumberOfDocuments(docs);
      return this;
    }

  }

}
