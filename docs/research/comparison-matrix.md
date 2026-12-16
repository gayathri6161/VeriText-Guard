# Existing Products Comparison Matrix — VeriText Guard

**Document ID:** `RES-CM-001`  
**Project:** VeriText Guard – AI-Generated Content & Plagiarism Detection System  
**Phase:** Step 2 – Research & Existing Product Analysis  
**Status:** Draft for Review

> [!NOTE]
> Comparison data reflects publicly documented features and pricing verified as of **December 16, 2026**. Where a vendor does not publicly disclose a detail (such as institutional pricing) or does not offer a capability, it is explicitly labeled rather than estimated.

---

## 1. Cross-Tool Comparison Matrix

| Comparison Criterion | **Turnitin** *(Category A)* | **Grammarly Plagiarism Checker** *(Category A)* | **Copyscape** *(Category A)* | **GPTZero** *(Category B)* | **Originality.ai** *(Category B)* | **Copyleaks** *(Category B)* | **VeriText Guard (Proposed Capstone)** |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Main Purpose & Functionality** | Institutional academic integrity & LMS similarity/AI review | Writing assistant with paid grammar, citation, plagiarism, and AI checks | Web duplicate-content detection, monitoring, and Private Index | Dedicated AI-content detector for educators/students with writing replay | Commercial AI, plagiarism, readability, and fact-checking suite | Enterprise/education AI, plagiarism, code, and OCR detection suite | Unified web app for dual plagiarism + AI-content analysis with role-governed combined reports & history |
| **Plagiarism Detection Capabilities** | Extensive proprietary web, journal, and student paper archive; manipulation flags | Web-page (16B+ claimed) & academic paper database matching | Live web index, Batch Search, Private Index, Copysentry alerts | Supplementary plagiarism checker in paid tiers | Web plagiarism check (verbatim, patchwork, mosaic) via extra credits | Live web, open-access journals, private DB, code & cross-language matching | Deterministic similarity analysis strictly against a **defined, admin-managed reference corpus** (public/synthetic/consented) |
| **AI-Generated Content Detection** | Institutional AI Writing Detection (300–30,000 words; select languages) | Built-in AI Detector & Authorship tracking in paid tiers | Not offered as a standalone probabilistic LLM detector | Core feature: multi-LLM probabilistic detection, sentence highlights, bypasser shield | Core feature: Lite/Turbo/Academic LLM detection models (~30 languages) | Core feature: multi-LLM detection (30+ languages) with AI Phrases & Source Match | **Probabilistic AI-content assessment** with likelihood band, contributing signals & mandatory uncertainty notice |
| **Supported Input Formats (Documented)** | `.doc`, `.docx`, text `.pdf`, `.txt`, `.rtf`, `.pptx`/`.ppt`, `.odt`, `.hwp`, `.wpd`, Google Docs (no image PDFs) | Text paste, `.docx`/text upload, Word, Google Docs, browser extensions | Text paste, live URLs, XML sitemaps, `.pdf`, `.doc`, `.docx` | Text paste, `.pdf`, `.doc`, `.docx`, `.txt`, `.rtf`, `.odt`, `.md`, OCR images, URL via API | Text paste, `.doc`, `.docx`, `.pdf`, URLs/full sites, browser & LMS extensions | `.pdf`, `.docx`, `.doc`, `.txt`, `.rtf`, `.odt`, `.pptx`, `.xlsx`, `.md`, `.LaTeX`, code files, OCR images | Validated **`.txt`, text-based `.pdf`, and `.docx`** uploads (MVP; no OCR for scanned PDFs) |
| **Report Generation & Presentation** | Interactive Similarity Report + separate/instructor AI indicator | Inline editor percentage, highlighted matches, source links, citation help | Web list of matching URLs, word overlap, or JSON/XML/HTML API output | Document score, sentence highlights, downloadable PDF report (paid tiers) | Web dashboard with AI %, plagiarism matches, readability, scan history | Interactive web report with AI phrase breakdown & matched sources | **Single Combined Report** (plagiarism + AI assessment + corpus scope + human-review disclaimer) & role-scoped History |
| **Target Users** | Universities, schools, instructors, publishers (LMS-mediated) | Students, individual writers, professionals, teams | Website owners, SEO teams, publishers, API developers | Teachers, students, academic admins, enterprises | Agencies, publishers, SEO teams, educators | Universities, K–12, enterprises, developers, students | **Students** (self-check), **Faculty / Reviewers** (upload & authorized review), **Administrators** (governance & audit) |
| **Key Advantages** | Deep LMS integration, vast academic archive, text-trick flags | Easy student access; combines editing, citations & checks | Low pay-per-search cost ($0.03+); Private Index; simple API | Sentence-level granularity; free tier; frames scores as probabilistic | Combines AI + plagiarism; selectable Academic model; team seats | Very broad file/code/OCR and multilingual support | Unified dual-check workflow, single Combined Report, open/transparent bounded corpus, RBAC + audit logs, self-hosted via Docker |
| **Key Limitations** | No individual student retail purchase; opaque pricing; separate/gated AI add-on; independent AI reliability critiques | Paid-only for plagiarism/AI; no academic audit logs or custom institutional corpus | No dedicated AI-content detector; web-focused rather than academic review | Independent studies show paraphrase sensitivity & ESL false-positive bias; paid PDF reports | No permanent free tier; double credit cost for AI + plagiarism; commercial focus | Paid credits for full use; vendor >99% claims challenged by independent paraphrase tests | Bounded local corpus (does not crawl entire internet); lexical limits on heavy paraphrasing; probabilistic AI uncertainty; capstone scale |
| **Pricing / Access Model** | Institutional annual contract only (pricing **not publicly disclosed**) | Free tier excludes checks; Pro **$30/mo** or **$144/yr**; Enterprise custom | Basic free; Premium **$0.03** (≤200 words) + **$0.01/100 words** | Free (10k words/mo); Paid **~$12.99–$45.99/mo** depending on plan/billing | Pay-as-you-go (~$30); Pro **~$12.95–$14.95/mo**; Enterprise **~$136.58–$179/mo** | Limited free checks; Personal **~$13.99–$16.99/mo**; Pro **~$74.99–$99.99/mo**; Enterprise custom | Open/self-hosted college capstone web app (Dockerized deployment; no per-word commercial paywall) |

---

## 2. Capability Coverage Summary

| Capability Area | Turnitin | Grammarly | Copyscape | GPTZero | Originality.ai | Copyleaks | VeriText Guard (MVP Target) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| Web / Internet Plagiarism Index | Yes | Yes | Yes | Partial (Paid) | Yes | Yes | **No** *(Defined Reference Corpus Only)* |
| Custom / Controlled Reference Corpus | Institutional | No | Yes (Private Index) | No | No | Yes (Private DB) | **Yes** *(Admin-Managed Corpus)* |
| Probabilistic AI-Content Assessment | Add-on / Tiered | Paid Tier | No | Yes | Yes | Yes | **Yes** *(Core Workflow `WF-06`)* |
| Unified Combined Report (Plagiarism + AI) | Separate/Partial | Inline Separate | No | Separate Utilities | Separate Credit Checks | Combined Dashboard | **Yes** *(Single Downloadable Report `WF-08`)* |
| Direct Student Self-Upload | LMS-Gated | Paid Only | Pay-per-Search | Freemium | Paid Credits | Freemium/Paid | **Yes** *(Built-in `ROLE_STUDENT`)* |
| Direct Faculty Upload & Authorized History | Yes | Team/Admin | Team Account | Yes | Team Account | Yes | **Yes** *(Built-in `ROLE_FACULTY`)* |
| Admin Audit Logs & Job Monitoring | Institutional | Enterprise | Account Usage | Enterprise | Enterprise | Enterprise | **Yes** *(Built-in `ROLE_ADMIN`)* |
| Explicit Mandatory Human-Review Framing | Policy Guidance | Limited | N/A | FAQ Guidance | Limited | Guidance | **Yes** *(Embedded on All Results & Reports)* |
