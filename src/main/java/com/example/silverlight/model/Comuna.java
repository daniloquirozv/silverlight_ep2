package com.example.silverlight.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "COMUNA")
public class Comuna {
    @Id
    @Column(name = "CODCOMUNA")
    private Long codComuna;

    @Column(name = "DESCRIPCION")
    private String descripcion;

    @Column(name = "CODCIUDAD")
    private Long codCiudad;
}
