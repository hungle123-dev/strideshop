/** Tag cache của Next: nơi đọc gắn vào, nơi sửa xóa đi (M5 plan D-9). Hai bên phải dùng cùng một chuỗi. */

/** Trang chi tiết của một phối màu. */
export const productTag = (colorwayCode: string) => `product:${colorwayCode}`;

/** Mọi danh sách sản phẩm: PLP và "Hàng mới". Lọc kiểu gì cũng có thể chứa sản phẩm vừa sửa. */
export const PRODUCT_LISTS_TAG = 'product-lists';
