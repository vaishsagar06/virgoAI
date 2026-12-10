package com.virgoai.pipeline.diagnosis;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class TicketController {

    private final TicketService tickets;

    public TicketController(TicketService tickets) {
        this.tickets = tickets;
    }

    /** Files a ticket for every failed run that doesn't have one yet. */
    @PostMapping("/tickets")
    public List<TicketRecord> fileAll() {
        return tickets.fileForAllFailed();
    }

    @PostMapping("/tickets/{runId}")
    public TicketRecord fileOne(@PathVariable("runId") String runId) {
        return tickets.fileFor(runId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No failed run " + runId));
    }

    @GetMapping("/tickets")
    public List<TicketRecord> all() {
        return tickets.all();
    }
}
