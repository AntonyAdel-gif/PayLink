package com.paylink.billerintegration.aquaco;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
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
 * Writes AquaCo's SOAP 1.1 requests and reads its answers, with the JDK's XML parser. Answers with a
 * DOCTYPE are refused, so a compromised or spoofed AquaCo cannot make PayLink read local files (XXE).
 */
final class AquaCoSoap {

    static final String SOAP_NS = "http://schemas.xmlsoap.org/soap/envelope/";
    static final String AQUA_NS = "http://aquaco.example/billing";

    private AquaCoSoap() {
    }

    /** A request envelope: {@code <aq:operation>} with the given child elements in order. */
    static String request(String operation, Map<String, String> fields) {
        StringBuilder xml = new StringBuilder(256)
                .append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<soap:Envelope xmlns:soap=\"").append(SOAP_NS).append("\" xmlns:aq=\"").append(AQUA_NS)
                .append("\"><soap:Body><aq:").append(operation).append('>');
        fields.forEach((name, value) -> xml.append("<aq:").append(name).append('>').append(escape(value))
                .append("</aq:").append(name).append('>'));
        return xml.append("</aq:").append(operation).append("></soap:Body></soap:Envelope>").toString();
    }

    /**
     * Reads an answer: the child elements of the first element in soap:Body, by local name. For a SOAP Fault,
     * the map holds {@code faultcode}, {@code faultstring} and AquaCo's {@code ErrorCode} from the detail.
     *
     * @throws AquaCoAnswerException if the answer is not a SOAP envelope AquaCo could have sent
     */
    static Answer parse(String xml) {
        Element body = firstChild(bodyOf(parseDocument(xml)))
                .orElseThrow(() -> new AquaCoAnswerException("soap:Body is empty"));
        Map<String, String> fields = new LinkedHashMap<>();
        collectLeaves(body, fields);
        return new Answer(body.getLocalName(), "Fault".equals(body.getLocalName()) && SOAP_NS.equals(
                body.getNamespaceURI()), fields);
    }

    /** A parsed answer. {@code operation} is e.g. PayBillResponse, or Fault. */
    record Answer(String operation, boolean fault, Map<String, String> fields) {

        String get(String name) {
            return fields.get(name);
        }
    }

    private static Element bodyOf(Document document) {
        NodeList bodies = document.getElementsByTagNameNS(SOAP_NS, "Body");
        if (bodies.getLength() == 0) {
            throw new AquaCoAnswerException("soap:Body is missing");
        }
        return (Element) bodies.item(0);
    }

    private static Optional<Element> firstChild(Element parent) {
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                return Optional.of(element);
            }
        }
        return Optional.empty();
    }

    /** Text of every element without element children, keyed by local name (detail/ErrorCode included). */
    private static void collectLeaves(Element element, Map<String, String> into) {
        boolean hasElementChild = false;
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element childElement) {
                hasElementChild = true;
                collectLeaves(childElement, into);
            }
        }
        if (!hasElementChild) {
            String name = element.getLocalName() != null ? element.getLocalName() : element.getNodeName();
            into.putIfAbsent(name, element.getTextContent().trim());
        }
    }

    private static Document parseDocument(String xml) {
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
            throw new AquaCoAnswerException("AquaCo's answer is not valid XML: " + e.getMessage());
        }
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
