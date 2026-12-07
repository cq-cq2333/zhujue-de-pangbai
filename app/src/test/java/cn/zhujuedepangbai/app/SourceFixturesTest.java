package cn.zhujuedepangbai.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class SourceFixturesTest {
    @Test
    public void replySpansThreeDaysAndTheRadioIsALaterSameDayEvent() throws Exception {
        List<Element> sources = readSources("reply-and-radio");
        assertEquals(4, sources.size());
        Element intention = sources.get(0);
        Element discussion = sources.get(1);
        Element reply = sources.get(2);
        Element radio = sources.get(3);

        assertEquals("2026-11-25", start(intention).toLocalDate().toString());
        assertEquals("2026-11-26", start(discussion).toLocalDate().toString());
        assertEquals("2026-11-27", start(reply).toLocalDate().toString());
        assertEquals("我想投那份工作。", intention.getTextContent());
        assertTrue(discussion.getTextContent().contains("那份工作"));
        assertEquals("对方回信了，原话是「想约你下周聊聊」。", reply.getTextContent());
        assertEquals(start(reply).toLocalDate(), start(radio).toLocalDate());
        assertTrue(start(radio).isAfter(start(reply)));
        assertTrue(radio.getTextContent().contains("收音机终于修好了"));
    }

    @Test
    public void exactAppointmentHasAQuoteAndEmptyHistoryHasNoSources() throws Exception {
        List<Element> appointment = readSources("appointment");
        assertEquals(1, appointment.size());
        assertTrue(appointment.get(0).getTextContent().contains("11 月 29 日下午 3 点"));
        assertTrue(readSources("empty").isEmpty());
    }

    @Test
    public void allSourcesHaveDistinctCitationIdsAndValidTimeRanges() throws Exception {
        Set<String> ids = new HashSet<>();
        for (String scenario : new String[] {"reply-and-radio", "appointment", "empty"}) {
            for (Element source : readSources(scenario)) {
                String id = source.getAttribute("id");
                assertFalse(id.isEmpty());
                assertTrue("Duplicate source " + id, ids.add(id));
                assertFalse(OffsetDateTime.parse(source.getAttribute("end")).isBefore(start(source)));
                String kind = source.getAttribute("kind");
                assertTrue("Unknown source kind " + kind, kind.equals("transcript") || kind.equals("note"));
            }
        }
    }

    private static OffsetDateTime start(Element source) {
        return OffsetDateTime.parse(source.getAttribute("start"));
    }

    private static List<Element> readSources(String scenario) throws Exception {
        String path = "/scenarios/" + scenario + ".xml";
        try (InputStream input = SourceFixturesTest.class.getResourceAsStream(path)) {
            assertNotNull(path, input);
            Element root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(input).getDocumentElement();
            assertEquals("sources", root.getTagName());
            NodeList nodes = root.getElementsByTagName("source");
            List<Element> sources = new ArrayList<>();
            for (int index = 0; index < nodes.getLength(); index++) {
                sources.add((Element) nodes.item(index));
            }
            return sources;
        }
    }
}
