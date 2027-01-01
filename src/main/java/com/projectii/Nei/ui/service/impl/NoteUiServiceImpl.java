package com.projectii.Nei.ui.service.impl;

import com.projectii.Nei.model.PageNote;
import com.projectii.Nei.repository.PageNoteRepository;
import com.projectii.Nei.ui.model.NoteItem;
import com.projectii.Nei.ui.service.NoteUiService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Primary
@Transactional
@RequiredArgsConstructor
public class NoteUiServiceImpl implements NoteUiService {
    private final PageNoteRepository repo;

    private final Map<UUID, NoteItem> cache = new ConcurrentHashMap<>();

    @Override
    public List<NoteItem> all() {
        return repo.findAll().stream()
                .map(p -> cache.computeIfAbsent(p.getId(),
                        id -> new NoteItem(p.getBody(), p.getColor(), p.getDate(), p.isStarred())))
                .toList();
    }

    @Override
    public void add(NoteItem n) {
        PageNote p = new PageNote();
        copy(n, p);
        cache.put(repo.save(p).getId(), n);
    }

    @Override
    public void save(NoteItem n) {
        idOf(n).flatMap(repo::findById).ifPresent(p -> copy(n, p));
    }

    @Override
    public void delete(NoteItem n) {
        idOf(n).ifPresent(id -> {
            repo.deleteById(id);
            cache.remove(id);
        });
    }

    private Optional<UUID> idOf(NoteItem n) {
        return cache.entrySet().stream().filter(e -> e.getValue() == n).map(Map.Entry::getKey).findFirst();
    }

    private void copy(NoteItem n, PageNote p) {
        p.setBody(n.text);
        p.setColor(n.color);
        p.setDate(n.date);
        p.setStarred(n.starred);
    }
}