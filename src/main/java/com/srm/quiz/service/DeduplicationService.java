package com.srm.quiz.service;

import com.srm.quiz.model.Event;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class DeduplicationService {

    private final Set<String> seen = new HashSet<>();

    public List<Event> filterNew(List<Event> incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return List.of();
        }
        List<Event> fresh = new ArrayList<>(incoming.size());
        for (Event e : incoming) {
            String key = e.getRoundId() + "|" + e.getParticipant();
            if (seen.add(key)) {
                fresh.add(e);
            }
        }
        return fresh;
    }

    public int seenCount() {
        return seen.size();
    }
}
