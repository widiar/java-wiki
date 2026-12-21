package local.dms.service.image;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Optional image-only preview. Never accept embedded editor data or active documents. */
final class DiagramSvg extends DefaultHandler {
    private static final String SVG = "http://www.w3.org/2000/svg";
    private static final Set<String> BLOCKED = Set.of("script", "iframe", "object", "embed", "link",
            "meta", "base", "form", "animate", "animatetransform", "animatemotion", "set");
    private int depth;

    static boolean valid(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > 5242880) return false;
        try {
            var factory = SAXParserFactory.newDefaultInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var parser = factory.newSAXParser();
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            parser.parse(new ByteArrayInputStream(bytes), new DiagramSvg());
            return true;
        } catch (ParserConfigurationException | IOException | SAXException invalid) {
            return false;
        }
    }

    @Override
    public void processingInstruction(String target, String data) throws SAXException {
        throw new SAXException();
    }

    @Override
    public void startElement(String uri, String local, String name, Attributes attributes) throws SAXException {
        if (++depth == 1 && (!SVG.equals(uri) || !"svg".equals(local))) throw new SAXException();
        if (depth > 128 || BLOCKED.contains(local.toLowerCase(Locale.ROOT))) throw new SAXException();
        for (int i = 0; i < attributes.getLength(); i++) {
            String key = attributes.getLocalName(i).toLowerCase(Locale.ROOT);
            if (key.startsWith("on") || "content".equals(key) && depth == 1) throw new SAXException();
            if (key.equals("href") || key.equals("src")) {
                String value = attributes.getValue(i).strip().toLowerCase(Locale.ROOT);
                if (!value.startsWith("#") && !value.startsWith("data:image/")) throw new SAXException();
            }
        }
    }

    @Override
    public void endElement(String uri, String local, String name) {
        depth--;
    }
}
