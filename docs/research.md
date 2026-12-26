# Research: digital banking in Sri Lanka

Collected December 2026, mostly from app store listings and press coverage, some of it several years old. Check the
banks' own sites before relying on a detail.

| | Sampath Vishwa | ComBank Digital | NDB NEOS | FriMi (NTB) | Nelum now |
|---|---|---|---|---|---|
| Balances and history | Yes | Yes | Yes | Yes | Yes |
| Transfers to other banks (CEFTS) | Yes | Yes | Yes | Yes | Simulated |
| Bill payments | Yes, scheduled too | Not confirmed | Yes | Yes | Yes |
| Second factor or biometrics | Biometrics reported | Second factor for third-party transfers | Biometrics | Biometrics | One-time code |
| Open an account online | Yes | Not confirmed | Yes, with video KYC | Yes | Roadmap |
| Card controls | Web card requests | Limits shown | On/off and limits | Block and limits | Roadmap |
| QR payments | Not confirmed | Not confirmed | Yes | LANKAQR | Roadmap |
| Savings goals | Not confirmed | Not confirmed | Not confirmed | Yes | Roadmap |

"Not confirmed" means the sources did not say, not that the feature is missing.

**What shaped the first version:** every platform has accounts, transfers, payees or templates, and bills, so
those come first. Reviews of these apps often complain about double charges and stuck payments. That is why idempotency,
reversal and recovery are built in from the start.

## Rules and limits

| Topic | What we found | In the code |
|---|---|---|
| CEFTS amount | Rs. 5 million per transaction in general | `cefts-max-amount` |
| CEFTS fee | At most Rs. 25 for internet and mobile banking | `cefts-fee` |
| JustPay | Rs. 150,000 per transaction (2026 circular) | Not used yet |
| Technology risk | CBSL Banking Act Direction No. 16 of 2021, amended by No. 5 of 2023 | See below |
| Personal data | Personal Data Protection Act No. 9 of 2022; key parts apply from 1 January 2027 | Encrypted columns, masking |

The daily limit of Rs. 1 million is our own choice, not a rule.

**Not verified:** the CBSL website refused automated access, so the text of Direction No. 16 of 2021 was not read. The
security design follows general good practice. It has not been checked against the Direction's clauses on
authentication and encryption. The CEFTS figures come from a news report about the circular. Read both originals before
claiming compliance.

## Sources

- [Sampath Vishwa services, Daily Mirror 2018](https://www.pressreader.com/sri-lanka/daily-mirror-sri-lanka/20181115/283334703317213)
- [Sampath Vishwa Retail app](https://apps.apple.com/app/id6478132816)
- [Commercial Bank digital banking, Daily Mirror 2018](https://www.pressreader.com/sri-lanka/daily-mirror-sri-lanka/20181115/283304638546141)
- [NDB revamps NEOS, Daily FT](https://www.ft.lk/financial-services/NDB-revamps-NEOS-with-exceptional-features/42-722130)
- [NDB NEOS app](https://apps.apple.com/lk/app/ndb-neos/id1467722307)
- [FriMi app](https://apps.apple.com/us/app/frimi/id1179695147)
- [CEFTS limits and fees, Daily FT 2025](https://ft.lk/business/CBSL-sets-maximum-limits-on-transaction-values-and-fees-of-CEFTs/34-773562)
- [CBSL circular 02 of 2025 (original, not read)](https://www.cbsl.gov.lk/sites/default/files/cbslweb_documents/laws/cdg/psd_circular_no_02_of_2025_e.pdf)
- [CBSL Direction No. 16 of 2021 (original, not read)](https://www.cbsl.gov.lk/sites/default/files/cbslweb_documents/laws/cdg/Banking_Act_Directions_No_16_of_2021.pdf)
- [Data protection from 1 January 2027, Daily FT](https://www.ft.lk/front-page/Data-protection-compliance-regime-takes-effect-on-1-Jan-2027/44-795776)
