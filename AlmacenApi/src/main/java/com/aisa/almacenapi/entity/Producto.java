package com.aisa.almacenapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "productos", uniqueConstraints = @UniqueConstraint(name = "uk_productos_codigo", columnNames = "codigo"))
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true, length = 50)
    private String codigo;

    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_medida_id")
    private UnidadMedida unidadMedida;

    @Min(0)
    @Column(name = "stock_minimo", nullable = false)
    private int stockMinimo;

    @DecimalMin(value = "0.000", message = "El stock actual no puede ser negativo")
    @Column(name = "stock_actual", nullable = false, precision = 12, scale = 3,
            columnDefinition = "DECIMAL(12,3) DEFAULT 0")
    @Builder.Default
    private BigDecimal stockActual = BigDecimal.ZERO;

    @DecimalMin(value = "0.0000", message = "El costo promedio no puede ser negativo")
    @Column(name = "costo_promedio", nullable = false, precision = 12, scale = 4,
            columnDefinition = "DECIMAL(12,4) DEFAULT 0")
    @Builder.Default
    private BigDecimal costoPromedio = BigDecimal.ZERO;

    @Column(name = "activo", nullable = false)
    @Builder.Default
    private boolean activo = true;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
