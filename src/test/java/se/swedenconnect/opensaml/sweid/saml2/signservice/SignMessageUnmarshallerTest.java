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

import javax.xml.namespace.QName;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.w3c.dom.Element;

import se.swedenconnect.opensaml.sweid.OpenSAMLTestBase;
import se.swedenconnect.opensaml.sweid.saml2.signservice.dss.SignMessage;

/**
 * Test cases for unmarshalling {@code SignMessage}.
 *
 * @author Martin Lindström (martin@idsec.se)
 */
public class SignMessageUnmarshallerTest extends OpenSAMLTestBase {

  @Test
  public void testAttributesInOtherNamespace() throws Exception {
    final String xml = "<csig:SignMessage xmlns:csig=\"http://id.elegnamnden.se/csig/1.1/dss-ext/ns\""
        + " xmlns:ext=\"http://www.example.com/ext\""
        + " MustShow=\"true\" ext:MustShow=\"false\""
        + " DisplayEntity=\"http://www.example.com/idp\" ext:DisplayEntity=\"http://www.example.com/other\""
        + " ext:MimeType=\"text/html\">"
        + "<csig:Message>VGhpcyBpcyB0aGUgc2lnbiBtZXNzYWdl</csig:Message>"
        + "</csig:SignMessage>";

    final SignMessage signMessage =
        unmarshall(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), SignMessage.class);

    Assertions.assertTrue(signMessage.isMustShow());
    Assertions.assertEquals("http://www.example.com/idp", signMessage.getDisplayEntity());
    Assertions.assertNull(signMessage.getMimeType());

    final QName extMimeType = new QName("http://www.example.com/ext", "MimeType", "ext");
    Assertions.assertEquals("text/html", signMessage.getUnknownAttributes().get(extMimeType));
    Assertions.assertEquals(3, signMessage.getUnknownAttributes().size());

    // The attributes in the other namespace are written back with their namespace
    signMessage.releaseDOM();
    final Element element = XMLObjectSupport.marshall(signMessage);
    Assertions.assertEquals("text/html", element.getAttributeNS("http://www.example.com/ext", "MimeType"));
    Assertions.assertFalse(element.hasAttributeNS(null, "MimeType"));
  }

}
