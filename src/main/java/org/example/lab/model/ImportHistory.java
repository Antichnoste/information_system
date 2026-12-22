package org.example.lab.model;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="import_history")
public class ImportHistory {
    @Id
    @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Integer id;

    @ManyToOne(optional=false)
    @JoinColumn(name="user_id", nullable=false)
    public AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable=false)
    public ImportStatus status;

    @Column(name="created_at", updatable=false)
    public Instant createdAt = Instant.now();

    @Column(name="added_count")
    public Integer addedCount;

    @Column(name="error_message")
    public String errorMessage;

    @Column(name="object_key")
    public String objectKey; // может быть null так как может быть status = FAILED

    @Column(name="original_name", columnDefinition="text")
    public String originalName;
}
