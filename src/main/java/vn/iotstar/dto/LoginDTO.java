package vn.iotstar.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginDTO {
    @NotBlank(message = "Vui lòng nhập username hoặc email")
    private String username;

    @NotBlank(message = "Vui lòng nhập mật khẩu")
    private String password;
}
