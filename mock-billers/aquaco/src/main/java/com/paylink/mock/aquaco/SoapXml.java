package com.paylink.mock.aquaco;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Reads and writes AquaCo's SOAP 1.1 envelopes with the JDK's XML parser (no extra libraries).
 * DOCTYPEs and external entities are refused, so a request cannot read files from the container (XXE).
 */
final class SoapXml {

    static final String SOAP_NS = "http://schemas.xmlsoap.org/soap/envelope/";
    static final String AQUA_NS = "http://aquaco.example/billing";

    private SoapXml() {
    }

    /** The first element inside soap:Body, e.g. GetBillRequest. */
    static Element parseOperation(String xml) {
        Document document = parse(xml);
        NodeList bodies = document.getElementsByTagNameNS(SOAP_NS, "Body");
        if (bodies.getLength() == 0) {
            throw new AquaCoFault("soap:Body is missing");
        }
        for (Node child = bodies.item(0).getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                return element;
            }
        }
        throw new AquaCoFault("soap:Body is empty");
    }

    /** Text of a direct child element, matched by local name, trimmed. */
    static Optional<String> childText(Element parent, String localName) {
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && localName.equals(element.getLocalName())) {
                String text = element.getTextContent();
                return text == null || text.isBlank() ? Optional.empty() : Optional.of(text.trim());
            }
        }
        return Optional.empty();
    }

    /** A soap:Envelope whose body is {@code <aq:operation>} with the given child elements in order. */
    static String envelope(String operation, Map<String, String> fields) {
        StringBuilder xml = new StringBuilder(256)
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<soap:Envelope xmlns:soap=\"").append(SOAP_NS)
                .append("\" xmlns:aq=\"").append(AQUA_NS).append("\">\n")
                .append("  <soap:Body>\n")
                .append("    <aq:").append(operation).append(">\n");
        fields.forEach((name, value) -> {
            if (value != null) {
                xml.append("      <aq:").append(name).append('>').append(escape(value))
                        .append("</aq:").append(name).append(">\n");
            }
        });
        return xml.append("    </aq:").append(operation).append(">\n")
                .append("  </soap:Body>\n")
                .append("</soap:Envelope>\n")
                .toString();
    }

    /** A SOAP 1.1 fault. AquaCo puts its own error code in detail/ErrorCode. */
    static String fault(String faultCode, AquaCoErrorCode errorCode, String message) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<soap:Envelope xmlns:soap=\"" + SOAP_NS + "\" xmlns:aq=\"" + AQUA_NS + "\">\n"
                + "  <soap:Body>\n"
                + "    <soap:Fault>\n"
                + "      <faultcode>soap:" + faultCode + "</faultcode>\n"
                + "      <faultstring>" + escape(message) + "</faultstring>\n"
                + "      <detail>\n"
                + "        <aq:ErrorCode>" + errorCode.name() + "</aq:ErrorCode>\n"
                + "      </detail>\n"
                + "    </soap:Fault>\n"
                + "  </soap:Body>\n"
                + "</soap:Envelope>\n";
    }

    private static Document parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            return builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new AquaCoFault("Request is not valid XML");
        }
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
