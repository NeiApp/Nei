package com.projectii.Nei.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "page_notes")
@Getter
@Setter
@NoArgsConstructor
public class PageNote {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(length = 20000)
    private String body;
    private String color;
    private LocalDate date;
    private boolean starred;
}
