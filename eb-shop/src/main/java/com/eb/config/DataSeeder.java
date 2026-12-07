package com.eb.config;

import com.eb.entity.*;
import com.eb.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Inserts demo data the first time the application starts (when the member table is empty).
 * Delete the ./data folder and restart to get a fresh copy.
 * All demo accounts use the password "demo1234".
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    public static final String DEMO_PASSWORD = "demo1234";

    private final MemberRepository memberRepository;
    private final ShippingAddressRepository addressRepository;
    private final ProductRepository productRepository;
    private final CartItemRepository cartItemRepository;
    private final CouponRepository couponRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(MemberRepository memberRepository, ShippingAddressRepository addressRepository,
                      ProductRepository productRepository, CartItemRepository cartItemRepository,
                      CouponRepository couponRepository, PasswordEncoder passwordEncoder) {
        this.memberRepository = memberRepository;
        this.addressRepository = addressRepository;
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
        this.couponRepository = couponRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (memberRepository.count() > 0) {
            return;
        }
        log.info("Seeding demo data ...");
        String hash = passwordEncoder.encode(DEMO_PASSWORD);

        // ---- members ----
        Member buyer = memberRepository.save(new Member("buyer@eb.com", hash, "王小明", null, "0912345678", 1_000));
        Member noAddressBuyer = memberRepository.save(new Member("noaddr@eb.com", hash, "陳小華", null, "0922333444", 5_000));
        Member lifeSeller = memberRepository.save(new Member("seller.life@eb.com", hash, "林美玲", "好日子生活館", "0933111222", 0));
        Member techSeller = memberRepository.save(new Member("seller.tech@eb.com", hash, "張志豪", "極客3C", "0955666777", 0));

        // ---- addresses (noAddressBuyer has none on purpose) ----
        addressRepository.save(new ShippingAddress(buyer, "王小明", "0912-345-678", "桃園市中壢區中大路300號", true));
        addressRepository.save(new ShippingAddress(buyer, "王小明", "0912-345-678", "台北市大安區羅斯福路四段1號（公司）", false));

        // ---- products ----
        Product bottle = productRepository.save(new Product(lifeSeller, "不鏽鋼保溫杯", "生活用品", 480, 10, ProductStatus.LISTED, "🥤"));
        Product candle = productRepository.save(new Product(lifeSeller, "香氛蠟燭", "生活用品", 199, 20, ProductStatus.LISTED, "🕯️"));
        Product tote = productRepository.save(new Product(lifeSeller, "帆布托特包", "包包", 300, 5, ProductStatus.LISTED, "👜"));
        Product mug = productRepository.save(new Product(lifeSeller, "陶瓷馬克杯", "生活用品", 350, 1, ProductStatus.LISTED, "☕"));
        Product soap = productRepository.save(new Product(lifeSeller, "手工皂禮盒", "生活用品", 260, 10, ProductStatus.DELISTED, "🧼"));
        Product earbuds = productRepository.save(new Product(techSeller, "藍牙耳機", "3C", 1_280, 8, ProductStatus.LISTED, "🎧"));
        Product laptop = productRepository.save(new Product(techSeller, "輕薄筆電", "3C", 25_900, 3, ProductStatus.LISTED, "💻"));
        productRepository.save(new Product(techSeller, "USB-C 充電線", "3C", 120, 50, ProductStatus.LISTED, "🔌"));

        // ---- carts ----
        cartItemRepository.save(new CartItem(buyer, bottle, 1));
        cartItemRepository.save(new CartItem(buyer, candle, 1));
        cartItemRepository.save(new CartItem(buyer, tote, 1));
        // Added when stock was 2; another buyer bought one since then -> "庫存不足" demo.
        cartItemRepository.save(new CartItem(buyer, mug, 2));
        // Added while listed; the seller delisted it afterwards -> "已下架" demo.
        cartItemRepository.save(new CartItem(buyer, soap, 1));
        cartItemRepository.save(new CartItem(buyer, earbuds, 1));
        cartItemRepository.save(new CartItem(buyer, laptop, 1));
        cartItemRepository.save(new CartItem(noAddressBuyer, tote, 1));

        // ---- coupons ----
        LocalDate today = LocalDate.now();
        couponRepository.save(new Coupon(buyer, "SAVE50", "滿 500 折 50", 50, 500, today.plusDays(30)));
        couponRepository.save(new Coupon(buyer, "BIG200", "滿 3,000 折 200", 200, 3_000, today.plusDays(30)));
        couponRepository.save(new Coupon(buyer, "OLD100", "滿 300 折 100（已過期）", 100, 300, today.minusDays(1)));
        Coupon used = new Coupon(buyer, "USED30", "滿 100 折 30（已使用）", 30, 100, today.plusDays(30));
        used.markUsed(LocalDateTime.now().minusDays(3));
        couponRepository.save(used);

        log.info("Demo data ready. Log in with buyer@eb.com / {}", DEMO_PASSWORD);
    }
}
