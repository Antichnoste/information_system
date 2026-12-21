package org.example.lab.model;
import jakarta.persistence.*;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;

@Entity
@Cacheable
@Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
@Table(name = "car")
public class Car {
    @Version
    @Column(nullable = false)
    public Long version;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String name;
    @Column(nullable = false)
    public boolean cool;
    public String color; // добавил так как нужна была операция со цветом
}
