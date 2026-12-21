package cintie.railway.catalogservice;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class Station {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;
  @NotBlank
  private String code;
  @NotBlank
  private String name;
  @NotBlank
  private String city;
  @NotBlank
  private String timezone = "Europe/Moscow";
}
