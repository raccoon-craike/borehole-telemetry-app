package ru.raccoon.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.raccoon.entity.Borehole;

import java.util.List;
import java.util.Optional;

@Repository
public interface BoreholeRepository extends JpaRepository<Borehole, Long> {

    Optional<Borehole> findByBoreholeCode(String boreholeCode);

    List<Borehole> findAllByIsActiveTrue();
}