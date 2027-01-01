package com.projectii.Nei.repository;

import com.projectii.Nei.model.PageNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PageNoteRepository extends JpaRepository<PageNote, UUID> {
}