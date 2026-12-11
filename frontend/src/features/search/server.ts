/** Phần chỉ chạy ở server của search: fetch có cache, Server Component, metadata. */
export { getAllProductPaths, getNewArrivals, searchProducts } from './api/search.server';
export { NewArrivals } from './components/new-arrivals';
export { ProductListingSkeleton, ProductListingView } from './components/product-listing-view';
export { listingMetadata } from './lib/listing-metadata';
