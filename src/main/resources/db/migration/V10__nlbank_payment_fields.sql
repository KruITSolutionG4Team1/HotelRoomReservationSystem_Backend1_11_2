-- NL Bank sandbox payments: store the hosted checkout URL with the payment intent

ALTER TABLE "payments"
  ADD COLUMN "nlbank_checkout_url" varchar(500) DEFAULT NULL;
