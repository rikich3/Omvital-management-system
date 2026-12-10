package pe.omvital.oms.reportes.application;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Bitácora efímera en RAM de lo que pasa en las sedes (no se persiste: el esquema reportes es inmutable). */
@Component
public class ActivityFeed {
    public record Item(String kind, Long sedeId, String title, String detail, LocalDateTime at) {}

    private static final int MAX = 60;
    private final Deque<Item> items = new ArrayDeque<>();

    public synchronized void push(String kind, Long sedeId, String title, String detail, LocalDateTime at) {
        items.addFirst(new Item(kind, sedeId, title, detail, at));
        while (items.size() > MAX) items.removeLast();
    }

    public synchronized List<Item> recent(Long sedeId, int limit) {
        return items.stream().filter(i -> sedeId == null || i.sedeId() == null || i.sedeId().equals(sedeId)).limit(limit).toList();
    }
}
