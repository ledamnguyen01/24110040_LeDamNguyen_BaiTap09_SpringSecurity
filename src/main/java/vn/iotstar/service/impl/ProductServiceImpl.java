package vn.iotstar.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import vn.iotstar.dto.ProductDTO;
import vn.iotstar.entity.Product;
import vn.iotstar.entity.User;
import vn.iotstar.mapper.ProductMapper;
import vn.iotstar.repository.ProductRepository;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.service.CloudinaryService;
import vn.iotstar.service.CloudinaryUploadResult;
import vn.iotstar.service.ProductService;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductMapper mapper;
    private final CloudinaryService cloudinaryService;

    @Override
    @Transactional(readOnly = true)
    public Page<ProductDTO> findAll(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "id")
        );
        return productRepository.search(keyword == null ? "" : keyword.trim(), pageable)
                .map(mapper::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDTO findById(Long id) {
        return mapper.toDTO(productRepository.findByIdWithUser(id)
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại")));
    }

    @Override
    @Transactional
    public ProductDTO create(ProductDTO dto, MultipartFile image) {
        User user = userRepository.findById(dto.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User không tồn tại"));

        Product product = mapper.toEntity(dto);
        product.setId(null);
        product.setName(dto.getName().trim());
        product.setDescription(dto.getDescription() == null ? null : dto.getDescription().trim());
        product.setUser(user);

        if (image != null && !image.isEmpty()) {
            CloudinaryUploadResult uploaded = cloudinaryService.upload(image);
            cloudinaryService.deleteOnRollback(uploaded.publicId());
            product.setImageUrl(uploaded.url() + "|" + uploaded.publicId());
        } else {
            product.setImageUrl(null);
        }

        return mapper.toDTO(productRepository.save(product));
    }

    @Override
    @Transactional
    public ProductDTO update(Long id, ProductDTO dto, MultipartFile image, Long actorId, boolean isAdmin) {
        Product product = productRepository.findByIdWithUser(id)
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại"));

        if (!isAdmin && !product.getUser().getId().equals(actorId)) {
            throw new AccessDeniedException("Bạn không có quyền sửa sản phẩm của người khác");
        }

        product.setName(dto.getName().trim());
        product.setDescription(dto.getDescription() == null ? null : dto.getDescription().trim());
        product.setPrice(dto.getPrice());

        if (image != null && !image.isEmpty()) {
            String oldPublicId = extractPublicId(product.getImageUrl());
            CloudinaryUploadResult uploaded = cloudinaryService.upload(image);
            cloudinaryService.deleteOnRollback(uploaded.publicId());
            product.setImageUrl(uploaded.url() + "|" + uploaded.publicId());
            if (oldPublicId != null) {
                cloudinaryService.deleteAfterCommit(oldPublicId);
            }
        }

        return mapper.toDTO(productRepository.save(product));
    }

    @Override
    @Transactional
    public void delete(Long id, Long actorId, boolean isAdmin) {
        Product product = productRepository.findByIdWithUser(id)
                .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không tồn tại"));

        if (!isAdmin && !product.getUser().getId().equals(actorId)) {
            throw new AccessDeniedException("Bạn không có quyền xóa sản phẩm của người khác");
        }

        String oldPublicId = extractPublicId(product.getImageUrl());
        productRepository.delete(product);
        if (oldPublicId != null) {
            cloudinaryService.deleteAfterCommit(oldPublicId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countProducts() {
        return productRepository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public long countByUser(Long userId) {
        return productRepository.countByUserId(userId);
    }

    private String extractPublicId(String imageUrl) {
        if (imageUrl == null || !imageUrl.contains("|")) {
            return null;
        }
        String id = imageUrl.substring(imageUrl.indexOf('|') + 1).trim();
        return id.isEmpty() ? null : id;
    }
}
