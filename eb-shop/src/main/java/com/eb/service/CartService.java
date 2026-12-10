package com.eb.service;

import com.eb.entity.CartItem;
import com.eb.entity.Member;
import com.eb.entity.Product;
import com.eb.repository.CartItemRepository;
import com.eb.repository.MemberRepository;
import com.eb.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Supporting use case Manage Shopping Cart (REQ4), simplified to what the
 * Place Order demo needs. Adding to the cart does NOT reserve stock.
 */
@Service
public class CartService {

    /** Cart items of one seller, shown as one group (REQ4). */
    public record SellerGroup(Member seller, List<CartItem> items) {}

    private final CartItemRepository cartItemRepository;
    private final MemberRepository memberRepository;
    private final ProductRepository productRepository;

    public CartService(CartItemRepository cartItemRepository, MemberRepository memberRepository,
                       ProductRepository productRepository) {
        this.cartItemRepository = cartItemRepository;
        this.memberRepository = memberRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<SellerGroup> getCartGroupedBySeller(Long buyerId) {
        Member buyer = memberRepository.findById(buyerId).orElseThrow();
        Map<Long, SellerGroup> groups = new LinkedHashMap<>();
        for (CartItem item : cartItemRepository.findByBuyerOrderByCartItemIdAsc(buyer)) {
            Member seller = item.getProduct().getSeller();
            groups.computeIfAbsent(seller.getMemberId(), id -> new SellerGroup(seller, new ArrayList<>()))
                    .items().add(item);
        }
        return new ArrayList<>(groups.values());
    }

    @Transactional
    public void addToCart(Long buyerId, Long productId) {
        // Lock the buyer's row first: two quick clicks on "加入購物車" are handled one after
        // the other, so they raise the quantity instead of creating two rows for one product.
        Member buyer = memberRepository.findForUpdate(buyerId).orElseThrow();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new CartException("找不到此商品"));
        if (!product.isListed()) {
            throw new CartException(product.getName() + " 目前未上架");
        }
        if (product.getSeller().getMemberId().equals(buyerId)) {
            throw new CartException("不能購買自己的商品");
        }
        if (product.getStock() <= 0) {
            throw new CartException(product.getName() + " 目前無庫存");
        }
        CartItem item = cartItemRepository.findByBuyerAndProduct(buyer, product).orElse(null);
        if (item == null) {
            cartItemRepository.save(new CartItem(buyer, product, 1));
            return;
        }
        int newQuantity = item.getQuantity() + 1;
        checkQuantity(product, newQuantity);
        item.setQuantity(newQuantity);
    }

    @Transactional
    public void updateQuantity(Long buyerId, Long cartItemId, int quantity) {
        CartItem item = ownItem(buyerId, cartItemId);
        checkQuantity(item.getProduct(), quantity);
        item.setQuantity(quantity);
    }

    /**
     * Saves the quantities typed on the cart page (cartItemId -> quantity), so they are
     * kept when the buyer presses "去結帳" without pressing "更新" first.
     * Only changed quantities are checked; an unchanged one is left for checkout to
     * report (e.g. stock dropped below the cart quantity, REQ5-2 case 1).
     * Runs in one transaction: if any quantity is invalid, none is saved.
     */
    @Transactional
    public void updateQuantities(Long buyerId, Map<Long, Integer> quantities) {
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            CartItem item = ownItem(buyerId, entry.getKey());
            int quantity = entry.getValue();
            if (item.getQuantity() != quantity) {
                checkQuantity(item.getProduct(), quantity);
                item.setQuantity(quantity);
            }
        }
    }

    @Transactional
    public void remove(Long buyerId, Long cartItemId) {
        cartItemRepository.delete(ownItem(buyerId, cartItemId));
    }

    @Transactional(readOnly = true)
    public long countItems(Member buyer) {
        return cartItemRepository.countByBuyer(buyer);
    }

    /** REQ4: 1 ≤ quantity ≤ min(stock, 99). */
    private void checkQuantity(Product product, int quantity) {
        int max = Math.min(product.getStock(), CartItem.MAX_QUANTITY);
        if (max <= 0) {
            throw new CartException(product.getName() + " 目前無庫存");
        }
        if (quantity < 1 || quantity > max) {
            throw new CartException(product.getName() + " 的數量須介於 1 至 " + max + " 之間");
        }
    }

    private CartItem ownItem(Long buyerId, Long cartItemId) {
        CartItem item = cartItemRepository.findById(cartItemId).orElse(null);
        if (item == null || !item.getBuyer().getMemberId().equals(buyerId)) {
            throw new CartException("找不到此購物車項目");
        }
        return item;
    }
}
