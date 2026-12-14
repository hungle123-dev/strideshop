-- V17: member carts (CART-05, FR-CART-04, M4 plan D-6). A customer has at most one cart: signing in
-- for the first time on two devices at once would otherwise leave two, and which one is "theirs"
-- would be luck. Guest carts keep customer_id NULL and NULLs never collide. The index behind the
-- constraint also serves the lookup of a signed-in customer's cart on every cart request.
ALTER TABLE cart.cart ADD CONSTRAINT uk_cart_customer UNIQUE (customer_id);
