package com.investmind.repository;

import com.investmind.entity.SnapshotCarteira;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SnapshotCarteiraRepository
        extends JpaRepository<SnapshotCarteira, Long> {

    Optional<SnapshotCarteira>
    findByUsuarioIdAndDataSnapshot(
            Long usuarioId,
            LocalDate dataSnapshot
    );

    List<SnapshotCarteira>
    findByUsuarioIdAndDataSnapshotBetweenOrderByDataSnapshotAsc(
            Long usuarioId,
            LocalDate inicio,
            LocalDate fim
    );

    Slice<SnapshotCarteira>
    findByUsuarioIdAndDataSnapshotBetweenOrderByDataSnapshotAscIdAsc(
            Long usuarioId,
            LocalDate inicio,
            LocalDate fim,
            Pageable pageable
    );

    List<SnapshotCarteira>
    findByUsuarioIdOrderByDataSnapshotAsc(
            Long usuarioId
    );

    Slice<SnapshotCarteira> findByUsuarioIdOrderByDataSnapshotAscIdAsc(
            Long usuarioId,
            Pageable pageable
    );
}
