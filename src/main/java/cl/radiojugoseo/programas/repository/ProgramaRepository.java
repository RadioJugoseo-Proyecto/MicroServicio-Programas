package cl.radiojugoseo.programas.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import cl.radiojugoseo.programas.entity.Programa;

public interface ProgramaRepository extends JpaRepository<Programa, Long> {

    // Cargar horarios junto con cada programa para construir la respuesta REST.
    @Override
    @EntityGraph(attributePaths = "horarios")
    List<Programa> findAll();

    @Override
    @EntityGraph(attributePaths = "horarios")
    Optional<Programa> findById(Long id);

    boolean existsBySlug(String slug);
}
