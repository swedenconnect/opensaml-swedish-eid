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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.w3c.dom.Element;

import se.swedenconnect.opensaml.sweid.OpenSAMLTestBase;
import se.swedenconnect.opensaml.sweid.saml2.signservice.build.SignMessageBuilder;
import se.swedenconnect.opensaml.sweid.saml2.signservice.dss.SignMessage;

/**
 * Test cases for marshalling {@code SignMessage}.
 *
 * @author Martin Lindström (martin@idsec.se)
 */
public class SignMessageMarshallerTest extends OpenSAMLTestBase {

  @Test
  public void testMustShowFormIsKept() throws Exception {
    for (final String value : new String[] { "1", "0", "true", "false" }) {
      final String xml = "<csig:SignMessage xmlns:csig=\"http://id.elegnamnden.se/csig/1.1/dss-ext/ns\""
          + " MustShow=\"" + value + "\">"
          + "<csig:Message>VGhpcyBpcyB0aGUgc2lnbiBtZXNzYWdl</csig:Message>"
          + "</csig:SignMessage>";

      final SignMessage signMessage =
          unmarshall(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), SignMessage.class);
      signMessage.releaseDOM();
      final Element element = XMLObjectSupport.marshall(signMessage);

      Assertions.assertEquals(value, element.getAttributeNS(null, SignMessage.MUST_SHOW_ATTR_NAME));
    }
  }

  @Test
  public void testMustShowFromBoolean() throws Exception {
    final SignMessage signMessage = SignMessageBuilder.builder()
        .mustShow(true)
        .message("This is the sign message")
        .build();
    final Element element = XMLObjectSupport.marshall(signMessage);

    Assertions.assertEquals("true", element.getAttributeNS(null, SignMessage.MUST_SHOW_ATTR_NAME));
  }

}
