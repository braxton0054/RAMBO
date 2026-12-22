-- Remove the initial placeholder plan rows. Subscription plans are now real
-- configuration created and priced by the platform administrator.
delete from plans
where code in ('STARTER', 'STANDARD', 'PREMIUM')
  and not exists (select 1 from school_subscriptions where plan_code = plans.code);
