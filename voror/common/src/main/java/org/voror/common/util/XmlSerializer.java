package org.voror.common.util;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBElement;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public abstract class XmlSerializer {

    public static <T> T deserializeFromString(Class cls, String xml, String xsdName)
            throws ParserConfigurationException, JAXBException, IOException, SAXException {

        String newXml = removeXmlStringNoNamespace(xml);

        InputStream is = new ByteArrayInputStream(newXml.getBytes(StandardCharsets.UTF_8));
        DocumentBuilder docBuilder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
        Document document = docBuilder.parse(is);

        return deserializeFromXmlDocument(cls, document, xsdName);
    }

    public static <T> T deserializeFromFile(Class cls, String filename, String xsdName)
            throws IOException, JAXBException, ParserConfigurationException, SAXException {
        Path path = Paths.get(filename);
        byte[] encoded = Files.readAllBytes(path);
        String configXml = new String(encoded, StandardCharsets.UTF_8);
        return deserializeFromString(cls, configXml, xsdName);
    }

    public static <T> T deserializeFromResource(Class cls, String xmlResourceName, String xsdName)
            throws ParserConfigurationException, JAXBException, IOException, SAXException {
        String xml = Resources.getResourceAsString(xmlResourceName);
        return deserializeFromString(cls, xml, xsdName);
    }

    public static <T> T deserializeFromFile(Class cls, Path file, String xsdName) throws Exception {
        String xml = Files.readString(file, StandardCharsets.UTF_8);
        return deserializeFromString(cls, xml, xsdName);
    }

    private static <T> T deserializeFromXmlDocument(Class cls, Document doc, String xsdName)
            throws ParserConfigurationException, JAXBException, IOException, SAXException {
        Schema schema = null;
        if (xsdName != null) {
            SchemaFactory sf = SchemaFactory.newInstance(javax.xml.XMLConstants.W3C_XML_SCHEMA_NS_URI);
            URL url = Resources.getResourceAsURLObject(xsdName);
            schema = sf.newSchema(url);
        }

        JAXBContext jc = JAXBContext.newInstance(cls);
        Unmarshaller unmarshaller = jc.createUnmarshaller();
        if (schema != null) {
            unmarshaller.setSchema(schema);
        }
        @SuppressWarnings("unchecked")
        JAXBElement<T> loader = (JAXBElement<T>) unmarshaller.unmarshal(doc);
        return loader.getValue();
    }

    public static String serializeToString(JAXBElement element, String xsdName) {
        StringWriter sw = new StringWriter();
        Class cls = element.getValue().getClass();

        try {
            Schema schema = null;
            if (xsdName != null) {
                SchemaFactory sf = SchemaFactory.newInstance(javax.xml.XMLConstants.W3C_XML_SCHEMA_NS_URI);
                URL url = Resources.getResourceAsURLObject(xsdName);
                schema = sf.newSchema(url);
            }

            JAXBContext jc = JAXBContext.newInstance(cls);
            Marshaller marshaller = jc.createMarshaller();
            if (schema != null) {
                marshaller.setSchema(schema);
            }
            marshaller.marshal(element, sw);

        } catch (JAXBException | SAXException | IOException e) {
            throw new RuntimeException(e);
        }

        return sw.toString();
    }

    private static String removeXmlStringNoNamespace(String xmlString) {
        return xmlString.replaceAll("xsi:noNamespaceSchemaLocation=.*?(\"|').*?(\"|')", "");
    }
}
