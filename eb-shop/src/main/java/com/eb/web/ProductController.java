package com.eb.web;

import com.eb.entity.ProductStatus;
import com.eb.repository.ProductRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Simple product list so items can be put back into the cart between demo runs. */
@Controller
public class ProductController {

    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @GetMapping("/products")
    public String list(Model model) {
        model.addAttribute("products", productRepository.findByStatusOrderByProductIdAsc(ProductStatus.LISTED));
        return "products";
    }
}
