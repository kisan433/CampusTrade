package com.example.campus.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campus.common.PageResult;
import com.example.campus.dto.ProductAuditRequest;
import com.example.campus.dto.ProductQueryRequest;
import com.example.campus.dto.ProductSaveRequest;
import com.example.campus.entity.Category;
import com.example.campus.entity.CampusTradeLocation;
import com.example.campus.entity.Favorite;
import com.example.campus.entity.Product;
import com.example.campus.entity.ProductImage;
import com.example.campus.entity.Report;
import com.example.campus.entity.Trade;
import com.example.campus.entity.User;
import com.example.campus.enums.ProductStatus;
import com.example.campus.enums.ReportStatus;
import com.example.campus.exception.BusinessException;
import com.example.campus.mapper.CampusTradeLocationMapper;
import com.example.campus.mapper.CategoryMapper;
import com.example.campus.mapper.FavoriteMapper;
import com.example.campus.mapper.ProductImageMapper;
import com.example.campus.mapper.ProductMapper;
import com.example.campus.mapper.ReportMapper;
import com.example.campus.mapper.TradeMapper;
import com.example.campus.mapper.UserMapper;
import com.example.campus.security.SecurityUtils;
import com.example.campus.service.ProductService;
import com.example.campus.service.SellerRatingService;
import com.example.campus.vo.AdminProductDetailVO;
import com.example.campus.vo.AdminUserVO;
import com.example.campus.vo.ProductDetailVO;
import com.example.campus.vo.ProductListVO;
import com.example.campus.vo.ReportVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements ProductService {

    /** ngram 分词器默认按 2 个字切分，短于该长度的关键词走不了全文索引 */
    private static final int FULLTEXT_MIN_KEYWORD_LENGTH = 2;

    private final CategoryMapper categoryMapper;
    private final CampusTradeLocationMapper campusTradeLocationMapper;
    private final UserMapper userMapper;
    private final ProductImageMapper productImageMapper;
    private final FavoriteMapper favoriteMapper;
    private final TradeMapper tradeMapper;
    private final ReportMapper reportMapper;
    private final SellerRatingService sellerRatingService;

    // ---------------- 查询 ----------------

    @Override
    public PageResult<ProductListVO> pagePublicProducts(ProductQueryRequest query) {
        // 状态写死为在售：公开列表绝不能让调用方指定 status，
        // 否则任何人都能翻出他人待审核或已被拒绝的商品
        return doPage(query, buildWrapper(query, ProductStatus.ON_SALE.name(), null));
    }

    @Override
    public PageResult<ProductListVO> pageMyProducts(Long userId, ProductQueryRequest query) {
        // 卖家ID由服务端强制，忽略 query 里的任何 userId，防止查别人的"我的商品"
        return doPage(query, buildWrapper(query, query.getStatus(), userId));
    }

    @Override
    public PageResult<ProductListVO> pageForAdmin(ProductQueryRequest query) {
        return doPage(query, buildWrapper(query, query.getStatus(), null));
    }

    @Override
    public ProductDetailVO getDetail(Long productId, Long currentUserId) {
        Product product = getExisting(productId);

        boolean owner = currentUserId != null && currentUserId.equals(product.getUserId());
        if (!owner) {
            increaseViewCount(productId);
            product.setViewCount(product.getViewCount() + 1);
        }

        ProductDetailVO vo = new ProductDetailVO();
        fillCommonDetail(vo, product);

        vo.setOwnedByCurrentUser(owner);

        if (currentUserId != null && !owner) {
            LambdaQueryWrapper<Favorite> favoriteWrapper = new LambdaQueryWrapper<>();
            favoriteWrapper.eq(Favorite::getUserId, currentUserId)
                    .eq(Favorite::getProductId, productId);
            vo.setFavorited(favoriteMapper.selectCount(favoriteWrapper) > 0);
        } else {
            vo.setFavorited(false);
        }

        // 审核拒绝原因属于平台内部信息，只对商品作者本人和管理员可见
        if (!owner && !SecurityUtils.isAdmin()) {
            vo.setRejectReason(null);
            vo.setRejectAdvice(null);
        } else {
            vo.setRejectReason(product.getRejectReason());
            vo.setRejectAdvice(product.getRejectAdvice());
        }

        return vo;
    }

    @Override
    public AdminProductDetailVO getAdminDetail(Long productId) {
        Product product = getExisting(productId);

        AdminProductDetailVO vo = new AdminProductDetailVO();
        // 复用买家侧的商品字段，但刻意不调用 increaseViewCount：
        // 管理员审核属于平台内部行为，不该抬高商品的浏览量
        fillCommonDetail(vo, product);
        // 拒绝原因属于审核结论，管理端必须能看到，否则无法判断是否重复送审
        vo.setRejectReason(product.getRejectReason());
        vo.setRejectAdvice(product.getRejectAdvice());
        // 管理员不是买家，收藏与"是否本人商品"对它没有意义
        vo.setOwnedByCurrentUser(false);
        vo.setFavorited(false);
        vo.setUpdatedAt(product.getUpdatedAt());

        Category category = categoryMapper.selectById(product.getCategoryId());
        vo.setCategoryStatus(category != null ? category.getStatus() : null);

        // 交易点可能已被管理员停用，审核时要连同状态一起提示
        CampusTradeLocation location = product.getCampusId() == null ? null
                : campusTradeLocationMapper.selectById(product.getCampusId());
        if (location != null) {
            vo.setCampusName(describeLocation(location));
            vo.setCampusStatus(location.getStatus());
        }

        User seller = userMapper.selectById(product.getUserId());
        vo.setSellerAccount(seller != null ? AdminUserVO.from(seller) : null);
        vo.setSellerOnSaleCount(countSellerProducts(product.getUserId(), ProductStatus.ON_SALE));
        vo.setSellerPendingCount(countSellerProducts(product.getUserId(), ProductStatus.PENDING));
        vo.setSellerRejectedCount(countSellerProducts(product.getUserId(), ProductStatus.REJECTED));

        LambdaQueryWrapper<Trade> tradeWrapper = new LambdaQueryWrapper<>();
        tradeWrapper.eq(Trade::getProductId, productId);
        vo.setProductTradeCount(Math.toIntExact(tradeMapper.selectCount(tradeWrapper)));

        fillReports(vo, productId);
        return vo;
    }

    @Override
    public List<ProductListVO> toListVOs(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return List.of();
        }

        Set<Long> productIds = products.stream().map(Product::getId).collect(Collectors.toSet());
        Set<Long> categoryIds = products.stream()
                .map(Product::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> sellerIds = products.stream()
                .map(Product::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, String> categoryNames = categoryIds.isEmpty() ? Map.of()
                : categoryMapper.selectBatchIds(categoryIds).stream()
                        .collect(Collectors.toMap(Category::getId, Category::getName));

        Map<Long, String> sellerNames = sellerIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(sellerIds).stream()
                        .collect(Collectors.toMap(User::getId, User::getNickname));

        // 一次取出本页所有商品的图片并按 sort 升序，toMap 的合并函数保留先出现的那张即封面
        LambdaQueryWrapper<ProductImage> imageWrapper = new LambdaQueryWrapper<>();
        imageWrapper.in(ProductImage::getProductId, productIds)
                .orderByAsc(ProductImage::getSort)
                .orderByAsc(ProductImage::getId);
        Map<Long, String> coverImages = productImageMapper.selectList(imageWrapper).stream()
                .collect(Collectors.toMap(ProductImage::getProductId, ProductImage::getImageUrl,
                        (first, second) -> first));

        return products.stream().map(product -> {
            ProductListVO vo = new ProductListVO();
            vo.setId(product.getId());
            vo.setTitle(product.getTitle());
            vo.setPrice(product.getPrice());
            vo.setCondition(product.getCondition());
            vo.setNegotiable(product.getNegotiable());
            vo.setCoverImage(coverImages.get(product.getId()));
            vo.setCategoryId(product.getCategoryId());
            vo.setCategoryName(categoryNames.get(product.getCategoryId()));
            vo.setSellerId(product.getUserId());
            vo.setSellerNickname(sellerNames.get(product.getUserId()));
            vo.setStatus(product.getStatus());
            vo.setViewCount(product.getViewCount());
            vo.setCreatedAt(product.getCreatedAt());
            return vo;
        }).toList();
    }

    @Override
    public Product getExisting(Long productId) {
        Product product = productId == null ? null : this.getById(productId);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        return product;
    }

    // ---------------- 写入 ----------------

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProduct(Long userId, ProductSaveRequest request) {
        requireCategoryExists(request.getCategoryId());

        Product product = new Product();
        applyRequest(product, request);
        product.setUserId(userId);
        // 提交即进入待审核，审核通过才会在公开列表出现（SRS 7.1 发布流程）
        product.setStatus(ProductStatus.PENDING.name());
        product.setViewCount(0);
        this.save(product);

        saveImages(product.getId(), request.getImageUrls());
        return product.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProduct(Long userId, Long productId, ProductSaveRequest request) {
        Product existing = getExisting(productId);
        requireOwner(existing, userId);

        String status = existing.getStatus();
        if (ProductStatus.RESERVED.name().equals(status) || ProductStatus.SOLD.name().equals(status)) {
            throw new BusinessException("交易进行中或已售出的商品不能修改");
        }
        requireCategoryExists(request.getCategoryId());

        // 刻意不用 updateById：它生成的 SQL 会跳过 null 字段，
        // 于是"客户端没传这个字段"和"客户端传了 null"无法区分，
        // 卖家清空校园交易点这类可选字段时旧值会静默残留。
        // 这里显式 set 每个可编辑字段，空值一律写成 NULL，
        // 语义即"编辑表单提交了什么，商品就是什么"。
        LambdaUpdateWrapper<Product> update = new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .set(Product::getTitle, request.getTitle())
                .set(Product::getCategoryId, request.getCategoryId())
                .set(Product::getPrice, request.getPrice())
                .set(Product::getCondition, request.getCondition())
                .set(Product::getUsageDuration, blankToNull(request.getUsageDuration()))
                .set(Product::getDescription, blankToNull(request.getDescription()))
                .set(Product::getDefectDescription, blankToNull(request.getDefectDescription()))
                .set(Product::getAccessoryDescription, blankToNull(request.getAccessoryDescription()))
                .set(Product::getOriginalPackage,
                        request.getOriginalPackage() == null ? 0 : request.getOriginalPackage())
                .set(Product::getNegotiable,
                        request.getNegotiable() == null ? 1 : request.getNegotiable())
                .set(Product::getCampusId, request.getCampusId())
                .set(Product::getLocationText, blankToNull(request.getLocationText()));

        // 被拒绝的商品修改后重新排队审核，其余状态保持不变
        if (ProductStatus.REJECTED.name().equals(status)) {
            update.set(Product::getStatus, ProductStatus.PENDING.name())
                    .set(Product::getRejectReason, "")
                    .set(Product::getRejectAdvice, "");
        }
        this.update(update);

        saveImages(productId, request.getImageUrls());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProduct(Long userId, Long productId) {
        Product existing = getExisting(productId);
        requireOwner(existing, userId);

        LambdaQueryWrapper<Trade> tradeWrapper = new LambdaQueryWrapper<>();
        tradeWrapper.eq(Trade::getProductId, productId);
        if (tradeMapper.selectCount(tradeWrapper) > 0) {
            // 已有交易记录的商品不能物理删除，否则交易与评价会指向不存在的商品
            throw new BusinessException("该商品已有交易记录，不能删除，可以选择下架");
        }

        LambdaQueryWrapper<ProductImage> imageWrapper = new LambdaQueryWrapper<>();
        imageWrapper.eq(ProductImage::getProductId, productId);
        productImageMapper.delete(imageWrapper);

        LambdaQueryWrapper<Favorite> favoriteWrapper = new LambdaQueryWrapper<>();
        favoriteWrapper.eq(Favorite::getProductId, productId);
        favoriteMapper.delete(favoriteWrapper);

        this.removeById(productId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offShelf(Long userId, Long productId) {
        Product existing = getExisting(productId);
        requireOwner(existing, userId);

        if (ProductStatus.RESERVED.name().equals(existing.getStatus())) {
            throw new BusinessException("商品已被预约，交易完成或取消后才能下架");
        }
        if (!ProductStatus.ON_SALE.name().equals(existing.getStatus())) {
            throw new BusinessException("只有在售商品可以下架");
        }

        // 条件更新：与"接受方案把商品预约掉"并发时只有一个能生效，
        // 否则会出现"交易以为商品已预约、商品却已下架"的错位
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getStatus, ProductStatus.ON_SALE.name())
                .set(Product::getStatus, ProductStatus.OFF_SHELF.name()));
        if (rows == 0) {
            throw new BusinessException("商品状态已变更，请刷新后重试");
        }
    }

    @Override
    public void increaseViewCount(Long productId) {
        // 原子自增。SQL 片段是硬编码常量、不含任何用户输入，不存在注入风险，
        // 相比"先查再写"可以避免并发浏览时计数丢失。
        this.update(new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .setSql("view_count = view_count + 1"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long productId, ProductAuditRequest request) {
        Product existing = getExisting(productId);
        if (!ProductStatus.PENDING.name().equals(existing.getStatus())) {
            throw new BusinessException("只有待审核的商品可以进行审核");
        }

        String targetStatus;
        String rejectReason = "";
        String rejectAdvice = "";
        if (Boolean.TRUE.equals(request.getApproved())) {
            targetStatus = ProductStatus.ON_SALE.name();
            // 通过时清空上一次可能留下的退回理由与修改意见
        } else {
            if (!StringUtils.hasText(request.getRejectReason())) {
                throw new BusinessException("退回商品时必须填写退回理由");
            }
            if (!StringUtils.hasText(request.getRejectAdvice())) {
                throw new BusinessException("退回商品时必须填写修改意见，让卖家知道怎么改");
            }
            targetStatus = ProductStatus.REJECTED.name();
            rejectReason = request.getRejectReason().trim();
            rejectAdvice = request.getRejectAdvice().trim();
        }

        // 条件更新：多个管理员同时审核同一商品时只有一个能落库。
        // 原来用"先查状态、再无条件 updateById"，并发下会有多次请求同时成功，
        // 相当于同一次审核被重复执行（并发测试实测 20 个请求里有 10 个返回成功）。
        int rows = this.baseMapper.update(null, new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, productId)
                .eq(Product::getStatus, ProductStatus.PENDING.name())
                .set(Product::getStatus, targetStatus)
                .set(Product::getRejectReason, rejectReason)
                .set(Product::getRejectAdvice, rejectAdvice));
        if (rows == 0) {
            throw new BusinessException("商品状态已变更，请刷新后重试");
        }
    }

    // ---------------- 内部方法 ----------------

    /**
     * 商品本身的字段（不含浏览量策略、收藏、拒绝原因等随调用者变化的字段），
     * 买家侧详情与管理端审核详情共用，避免两边字段漏配。
     */
    private void fillCommonDetail(ProductDetailVO vo, Product product) {
        vo.setId(product.getId());
        vo.setTitle(product.getTitle());
        vo.setDescription(product.getDescription());
        vo.setPrice(product.getPrice());
        vo.setCondition(product.getCondition());
        vo.setUsageDuration(product.getUsageDuration());
        vo.setDefectDescription(product.getDefectDescription());
        vo.setAccessoryDescription(product.getAccessoryDescription());
        vo.setOriginalPackage(product.getOriginalPackage());
        vo.setNegotiable(product.getNegotiable());
        vo.setCampusId(product.getCampusId());
        vo.setLocationText(product.getLocationText());
        vo.setStatus(product.getStatus());
        vo.setViewCount(product.getViewCount());
        vo.setCreatedAt(product.getCreatedAt());
        vo.setCategoryId(product.getCategoryId());

        Category category = categoryMapper.selectById(product.getCategoryId());
        vo.setCategoryName(category != null ? category.getName() : null);

        LambdaQueryWrapper<ProductImage> imageWrapper = new LambdaQueryWrapper<>();
        imageWrapper.eq(ProductImage::getProductId, product.getId())
                .orderByAsc(ProductImage::getSort)
                .orderByAsc(ProductImage::getId);
        vo.setImages(productImageMapper.selectList(imageWrapper).stream()
                .map(ProductImage::getImageUrl)
                .toList());

        vo.setSeller(sellerRatingService.getSellerCredit(product.getUserId()));
    }

    /** 校园交易点展示文案，与前端下拉框保持一致：校区 · 名称（区域） */
    private String describeLocation(CampusTradeLocation location) {
        String base = location.getCampus() + " · " + location.getName();
        return StringUtils.hasText(location.getArea())
                ? base + "（" + location.getArea() + "）" : base;
    }

    private Integer countSellerProducts(Long sellerId, ProductStatus status) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Product::getUserId, sellerId)
                .eq(Product::getStatus, status.name());
        return Math.toIntExact(this.count(wrapper));
    }

    /** 该商品的举报记录与计数，管理员据此判断是否放行 */
    private void fillReports(AdminProductDetailVO vo, Long productId) {
        LambdaQueryWrapper<Report> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Report::getProductId, productId)
                .orderByDesc(Report::getCreatedAt)
                .orderByDesc(Report::getId);
        List<Report> reports = reportMapper.selectList(wrapper);

        vo.setReportCount(reports.size());
        vo.setPendingReportCount(Math.toIntExact(reports.stream()
                .filter(report -> ReportStatus.PENDING.name().equals(report.getStatus())
                        || ReportStatus.PROCESSING.name().equals(report.getStatus()))
                .count()));
        vo.setReports(toProductReportVOs(reports));
    }

    private List<ReportVO> toProductReportVOs(List<Report> reports) {
        if (reports.isEmpty()) {
            return List.of();
        }

        Set<Long> reporterIds = reports.stream()
                .map(Report::getReporterId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> reporters = reporterIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(reporterIds).stream()
                        .collect(Collectors.toMap(User::getId, user -> user));

        return reports.stream().map(report -> {
            ReportVO vo = new ReportVO();
            vo.setId(report.getId());
            vo.setReportType(report.getReportType());
            vo.setStatus(report.getStatus());
            vo.setReason(report.getReason());
            vo.setDescription(report.getDescription());
            vo.setReporterId(report.getReporterId());
            User reporter = reporters.get(report.getReporterId());
            vo.setReporterNickname(reporter != null ? reporter.getNickname() : null);
            vo.setProductId(report.getProductId());
            vo.setHandlerId(report.getHandlerId());
            vo.setHandleResult(report.getHandleResult());
            vo.setHandledAt(report.getHandledAt());
            vo.setCreatedAt(report.getCreatedAt());
            return vo;
        }).toList();
    }

    private PageResult<ProductListVO> doPage(ProductQueryRequest query, LambdaQueryWrapper<Product> wrapper) {
        Page<Product> page = this.page(
                new Page<>(PageResult.normalizeCurrent(query.getCurrent()),
                        PageResult.normalizeSize(query.getSize())),
                wrapper);
        return PageResult.of(page, toListVOs(page.getRecords()));
    }

    private LambdaQueryWrapper<Product> buildWrapper(ProductQueryRequest query, String status, Long forceUserId) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        applyKeyword(wrapper, query.getKeyword());
        wrapper.eq(query.getCategoryId() != null, Product::getCategoryId, query.getCategoryId())
                .eq(StringUtils.hasText(query.getCondition()), Product::getCondition, query.getCondition())
                .ge(query.getMinPrice() != null, Product::getPrice, query.getMinPrice())
                .le(query.getMaxPrice() != null, Product::getPrice, query.getMaxPrice())
                .eq(StringUtils.hasText(status), Product::getStatus, status)
                .eq(query.getSellerId() != null, Product::getUserId, query.getSellerId())
                .eq(forceUserId != null, Product::getUserId, forceUserId);
        applySorting(wrapper, query.getSortBy(), query.getSortOrder());
        return wrapper;
    }

    /**
     * 关键词检索。
     *
     * 长度达到 ngram 分词下限时走 title + description 的全文索引 ft_product_search，
     * 索引能真正用上，搜索范围也从"仅标题"扩到"标题 + 描述"；
     * 短于下限的单字关键词没有对应的 bigram，用 MATCH 会一条都搜不到，因此退回标题 LIKE。
     *
     * 关键词以占位符 {0} 绑定进 SQL，不参与字符串拼接（SRS 27.2）。
     */
    private void applyKeyword(LambdaQueryWrapper<Product> wrapper, String rawKeyword) {
        if (!StringUtils.hasText(rawKeyword)) {
            return;
        }
        String keyword = rawKeyword.trim();
        if (keyword.length() >= FULLTEXT_MIN_KEYWORD_LENGTH) {
            wrapper.apply("MATCH(title, description) AGAINST ({0})", keyword);
        } else {
            wrapper.like(Product::getTitle, keyword);
        }
    }

    /**
     * 排序字段白名单。前端传来的字符串只用于选择预定义的列，
     * 绝不拼进 ORDER BY（SRS 27.2 / 计划书 17.1）。
     * 未知字段一律回落到"最新优先"，不报错也不透传。
     */
    private void applySorting(LambdaQueryWrapper<Product> wrapper, String sortBy, String sortOrder) {
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        switch (sortBy == null ? "" : sortBy) {
            case "price" -> wrapper.orderBy(true, asc, Product::getPrice);
            case "view_count" -> wrapper.orderBy(true, asc, Product::getViewCount);
            default -> wrapper.orderByDesc(Product::getCreatedAt).orderByDesc(Product::getId);
        }
    }

    private void applyRequest(Product product, ProductSaveRequest request) {
        product.setTitle(request.getTitle());
        product.setCategoryId(request.getCategoryId());
        product.setPrice(request.getPrice());
        product.setCondition(request.getCondition());
        // 表单里的空串按"未填写"处理，统一存 NULL，避免 "" 与 NULL 两种空值混用
        product.setUsageDuration(blankToNull(request.getUsageDuration()));
        product.setDescription(blankToNull(request.getDescription()));
        product.setDefectDescription(blankToNull(request.getDefectDescription()));
        product.setAccessoryDescription(blankToNull(request.getAccessoryDescription()));
        // 显式给默认值，不依赖"MP 跳过 null 字段 + DB 默认值"的隐式配合
        product.setOriginalPackage(request.getOriginalPackage() == null ? 0 : request.getOriginalPackage());
        product.setNegotiable(request.getNegotiable() == null ? 1 : request.getNegotiable());
        product.setCampusId(request.getCampusId());
        product.setLocationText(blankToNull(request.getLocationText()));
    }

    /** 空串与纯空白都视为"未填写"，存 NULL；其余原样保留，不trim掉用户排版 */
    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value : null;
    }

    private void requireCategoryExists(Long categoryId) {
        Category category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException("商品分类不存在");
        }
        if (!Integer.valueOf(1).equals(category.getStatus())) {
            throw new BusinessException("该商品分类已停用，请重新选择");
        }
    }

    /** 归属权检查。前端隐藏按钮不能代替后端授权（计划书 17.4） */
    private void requireOwner(Product product, Long userId) {
        if (userId == null || !userId.equals(product.getUserId())) {
            throw new BusinessException("无权操作他人商品");
        }
    }

    /** 图片全量替换：先删后插，编辑时不必比对增删 */
    private void saveImages(Long productId, List<String> imageUrls) {
        LambdaQueryWrapper<ProductImage> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(ProductImage::getProductId, productId);
        productImageMapper.delete(deleteWrapper);

        if (imageUrls == null || imageUrls.isEmpty()) {
            return;
        }

        int sort = 0;
        for (String url : imageUrls) {
            if (!StringUtils.hasText(url)) {
                continue;
            }
            String trimmed = url.trim();
            // 只接受本站上传接口产出的路径，避免存任意外链或伪协议地址
            if (!trimmed.startsWith("/uploads/")) {
                throw new BusinessException("图片地址不合法，请重新上传");
            }
            ProductImage image = new ProductImage();
            image.setProductId(productId);
            image.setImageUrl(trimmed);
            image.setSort(sort++);
            productImageMapper.insert(image);
        }
    }
}
