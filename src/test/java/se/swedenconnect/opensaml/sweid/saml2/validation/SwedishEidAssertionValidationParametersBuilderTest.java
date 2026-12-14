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
package se.swedenconnect.opensaml.sweid.saml2.validation;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.opensaml.saml.common.assertion.ValidationContext;

import se.swedenconnect.opensaml.sweid.OpenSAMLTestBase;
import se.swedenconnect.opensaml.sweid.saml2.attribute.AttributeConstants;

/**
 * Test cases for {@code SwedishEidAssertionValidationParametersBuilder}.
 *
 * @author Martin Lindström (martin@idsec.se)
 */
public class SwedishEidAssertionValidationParametersBuilderTest extends OpenSAMLTestBase {

  private static final List<String> DEFAULT_SCOPED_ATTRIBUTES =
      List.of(AttributeConstants.ATTRIBUTE_NAME_ORG_AFFILIATION);

  @Test
  public void testScopedAttributesDefault() {
    final ValidationContext context = SwedishEidAssertionValidationParametersBuilder.builder().build();
    Assertions.assertEquals(DEFAULT_SCOPED_ATTRIBUTES, getScopedAttributes(context));
  }

  @Test
  public void testScopedAttributesNull() {
    final ValidationContext context = SwedishEidAssertionValidationParametersBuilder.builder()
        .scopedAttributes(null)
        .build();
    Assertions.assertEquals(DEFAULT_SCOPED_ATTRIBUTES, getScopedAttributes(context));
  }

  @Test
  public void testScopedAttributesEmpty() {
    final ValidationContext context = SwedishEidAssertionValidationParametersBuilder.builder()
        .scopedAttributes(Collections.emptyList())
        .build();
    Assertions.assertEquals(Collections.emptyList(), getScopedAttributes(context));
  }

  @Test
  public void testScopedAttributesAssigned() {
    final List<String> scoped = List.of("urn:oid:1.3.6.1.4.1.5923.1.1.1.6");
    final ValidationContext context = SwedishEidAssertionValidationParametersBuilder.builder()
        .scopedAttributes(scoped)
        .build();
    Assertions.assertEquals(scoped, getScopedAttributes(context));
  }

  private static Object getScopedAttributes(final ValidationContext context) {
    return context.getStaticParameters().get(SwedishEidAttributeStatementValidator.SCOPED_ATTRIBUTES);
  }

}
