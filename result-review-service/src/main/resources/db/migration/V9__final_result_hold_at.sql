-- §9.3/§9.5: thời điểm bật retention_hold — nền cho metric retention_hold_age_days.
-- hold chỉ được bật bởi remark (cùng tx với Review REMARK OPEN) và tắt khi
-- withdraw/DISMISS/re-finalize; null khi không hold.
ALTER TABLE final_result ADD COLUMN IF NOT EXISTS retention_hold_at timestamptz;
