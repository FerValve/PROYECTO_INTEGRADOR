package com.aisa.almacenapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "movimiento_detalles",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_movimiento_detalle_movimiento_producto",
                columnNames = {"movimiento_id", "producto_id"}),
        indexes = {
                @Index(name = "idx_movimiento_detalle_producto", columnList = "producto_id"),
                @Index(name = "idx_movimiento_detalle_movimiento", columnList = "movimiento_id")
        })
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class MovimientoDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "movimiento_id", nullable = false)
    private Movimiento movimiento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(name = "cantidad", nullable = false, precision = 12, scale = 3)
    private BigDecimal cantidad;

    @Column(name = "costo_unitario", nullable = false, precision = 12, scale = 4)
    private BigDecimal costoUnitario;

    @Column(name = "subtotal", nullable = false, precision = 14, scale = 4)
    private BigDecimal subtotal;

    @Column(name = "saldo_cantidad", nullable = false, precision = 12, scale = 3)
    private BigDecimal saldoCantidad;

    @Column(name = "saldo_costo_promedio", nullable = false, precision = 12, scale = 4)
    private BigDecimal saldoCostoPromedio;

    @Column(name = "saldo_anulado_cantidad", precision = 12, scale = 3)
    private BigDecimal saldoAnuladoCantidad;

    @Column(name = "saldo_anulado_costo_promedio", precision = 12, scale = 4)
    private BigDecimal saldoAnuladoCostoPromedio;
}
