package vn.iotstar.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.iotstar.dto.ProductDTO;
import vn.iotstar.security.CustomUserDetails;
import vn.iotstar.service.ProductService;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String keyword,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "5") int size,
                       Authentication authentication,
                       Model model) {
        CustomUserDetails currentUser = (CustomUserDetails) authentication.getPrincipal();
        model.addAttribute("products", productService.findAll(keyword, page, size));
        model.addAttribute("totalProducts", productService.countProducts());
        model.addAttribute("myProductCount", productService.countByUser(currentUser.getId()));
        model.addAttribute("currentUserId", currentUser.getId());
        model.addAttribute("isAdmin", currentUser.isAdmin());
        model.addAttribute("keyword", keyword);
        model.addAttribute("size", size);
        return "products/list";
    }

    @GetMapping("/create")
    public String create(Model model) {
        model.addAttribute("productDTO", new ProductDTO());
        model.addAttribute("mode", "create");
        return "products/form";
    }

    @PostMapping("/create")
    public String create(@Valid @ModelAttribute ProductDTO dto,
                         BindingResult result,
                         @RequestParam(required = false) MultipartFile image,
                         Authentication authentication,
                         Model model,
                         RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("mode", "create");
            return "products/form";
        }
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        dto.setUserId(user.getId());
        try {
            productService.create(dto, image);
            redirect.addFlashAttribute("success", "Thêm sản phẩm thành công.");
            return "redirect:/products";
        } catch (IllegalArgumentException | IllegalStateException e) {
            result.reject("product.error", e.getMessage());
            model.addAttribute("mode", "create");
            return "products/form";
        }
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Long id, Authentication authentication, Model model) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        ProductDTO existing = productService.findById(id);
        if (!user.isAdmin() && !user.getId().equals(existing.getUserId())) {
            throw new AccessDeniedException("Bạn không có quyền sửa sản phẩm của người khác");
        }
        model.addAttribute("productDTO", existing);
        model.addAttribute("mode", "edit");
        return "products/form";
    }

    @PostMapping("/edit/{id}")
    public String edit(@PathVariable Long id,
                       @Valid @ModelAttribute ProductDTO dto,
                       BindingResult result,
                       @RequestParam(required = false) MultipartFile image,
                       Authentication authentication,
                       Model model,
                       RedirectAttributes redirect) {
        if (result.hasErrors()) {
            dto.setId(id);
            dto.setImageUrl(productService.findById(id).getImageUrl());
            model.addAttribute("mode", "edit");
            return "products/form";
        }
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        try {
            productService.update(id, dto, image, user.getId(), user.isAdmin());
            redirect.addFlashAttribute("success", "Cập nhật sản phẩm thành công.");
            return "redirect:/products";
        } catch (IllegalArgumentException | IllegalStateException e) {
            dto.setId(id);
            dto.setImageUrl(productService.findById(id).getImageUrl());
            result.reject("product.error", e.getMessage());
            model.addAttribute("mode", "edit");
            return "products/form";
        }
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id,
                         Authentication authentication,
                         RedirectAttributes redirect) {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        try {
            productService.delete(id, user.getId(), user.isAdmin());
            redirect.addFlashAttribute("success", "Xóa sản phẩm thành công.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/products";
    }
}
