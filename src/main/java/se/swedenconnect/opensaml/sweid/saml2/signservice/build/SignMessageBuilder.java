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
package se.swedenconnect.opensaml.sweid.saml2.signservice.build;

import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.opensaml.core.xml.util.XMLObjectSupport;

import se.swedenconnect.opensaml.common.builder.AbstractSAMLObjectBuilder;
import se.swedenconnect.opensaml.sweid.saml2.signservice.SignMessageEncrypter;
import se.swedenconnect.opensaml.sweid.saml2.signservice.dss.Message;
import se.swedenconnect.opensaml.sweid.saml2.signservice.dss.SignMessage;
import se.swedenconnect.opensaml.sweid.saml2.signservice.dss.SignMessageMimeTypeEnum;

/**
 * Creates a {@link SignMessage} instance using the builder patterns.
 *
 * @author Martin Lindström (martin@idsec.se)
 */
public class SignMessageBuilder extends AbstractSAMLObjectBuilder<SignMessage> {

  /**
   * Utility method that creates a builder.
   *
   * @return a builder
   */
  @Nonnull
  public static SignMessageBuilder builder() {
    return new SignMessageBuilder();
  }

  /**
   * Assigns the message to include.
   * <p>
   * If the message should be encrypted, use {@link SignMessageEncrypter} after the {@code SignMessage} has been built.
   * </p>
   *
   * @param message the message to include (in cleartext), or null to remove a previously assigned message
   * @return the builder
   */
  @Nonnull
  public SignMessageBuilder message(@Nullable final String message) {
    if (message == null) {
      this.object().setMessage(null);
      return this;
    }
    final Message msg = (Message) XMLObjectSupport.buildXMLObject(Message.DEFAULT_ELEMENT_NAME);
    msg.setContent(message);
    this.object().setMessage(msg);
    return this;
  }

  /**
   * Assigns the entityID of the entity responsible for displaying the sign message to the signer. When the sign message
   * is encrypted, then this entity is also the holder of the private decryption key necessary to decrypt the sign
   * message.
   *
   * @param displayEntity the entityID of the recipient
   * @return the builder
   */
  @Nonnull
  public SignMessageBuilder displayEntity(@Nullable final String displayEntity) {
    this.object().setDisplayEntity(displayEntity);
    return this;
  }

  /**
   * Assigns the MIME type of the message.
   *
   * @param mimeType the MIME type
   * @return the builder
   */
  @Nonnull
  public SignMessageBuilder mimeType(@Nullable final SignMessageMimeTypeEnum mimeType) {
    this.object().setMimeType(mimeType);
    return this;
  }

  /**
   * Assigns the {@code MustShow} attribute. When this parameter is set to {@code true} then the requested signature
   * MUST NOT be created unless this message has been displayed and accepted by the signer.
   *
   * @param mustShow the must show flag
   * @return the builder
   */
  @Nonnull
  public SignMessageBuilder mustShow(@Nullable final Boolean mustShow) {
    this.object().setMustShow(mustShow);
    return this;
  }

  /** {@inheritDoc} */
  @Nonnull
  @Override
  protected Class<SignMessage> getObjectType() {
    return SignMessage.class;
  }

}
