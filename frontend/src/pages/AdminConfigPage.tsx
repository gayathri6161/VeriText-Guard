import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type FormEvent
} from "react";
import { fetchAdminConfig, updateAdminConfig } from "../services/adminService";
import { ApiClientError } from "../services/apiClient";
import type { AdminConfig } from "../types/admin";

interface ConfigFormValues {
  maxUploadBytes: string;
  minWordCount: string;
  maxWordCount: string;
  retentionDays: string;
  orphanGraceMinutes: string;
  staleJobTimeoutMinutes: string;
}

function toFormValues(cfg: AdminConfig): ConfigFormValues {
  return {
    maxUploadBytes: String(cfg.maxUploadBytes),
    minWordCount: String(cfg.minWordCount),
    maxWordCount: String(cfg.maxWordCount),
    retentionDays: String(cfg.retentionDays),
    orphanGraceMinutes: String(cfg.orphanGraceMinutes),
    staleJobTimeoutMinutes: String(cfg.staleJobTimeoutMinutes)
  };
}

function parseStrictInt(raw: string): number | null {
  const trimmed = raw.trim();
  if (!/^\d+$/.test(trimmed)) {
    return null;
  }
  const num = Number(trimmed);
  return Number.isSafeInteger(num) ? num : null;
}

export function AdminConfigPage() {
  const [loadedConfig, setLoadedConfig] = useState<AdminConfig | null>(null);
  const [formValues, setFormValues] = useState<ConfigFormValues>({
    maxUploadBytes: "",
    minWordCount: "",
    maxWordCount: "",
    retentionDays: "",
    orphanGraceMinutes: "",
    staleJobTimeoutMinutes: ""
  });

  const [loading, setLoading] = useState<boolean>(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [saving, setSaving] = useState<boolean>(false);
  const [validationErrors, setValidationErrors] = useState<string[]>([]);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saveSuccess, setSaveSuccess] = useState<string | null>(null);

  const loadGenerationRef = useRef<number>(0);
  const savingLockRef = useRef<boolean>(false);

  const loadConfig = useCallback(async () => {
    const gen = loadGenerationRef.current + 1;
    loadGenerationRef.current = gen;
    setLoading(true);
    setLoadError(null);

    try {
      const cfg = await fetchAdminConfig();
      if (loadGenerationRef.current !== gen) {
        return;
      }
      setLoadedConfig(cfg);
      setFormValues(toFormValues(cfg));
    } catch (err) {
      if (loadGenerationRef.current !== gen) {
        return;
      }
      setLoadedConfig(null);
      setLoadError(
        err instanceof ApiClientError
          ? err.message
          : "Failed to load runtime configuration."
      );
    } finally {
      if (loadGenerationRef.current === gen) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    void loadConfig();
    return () => {
      loadGenerationRef.current += 1;
    };
  }, [loadConfig]);

  const validateBeforeSave = (): {
    validPayload?: {
      maxUploadBytes: number;
      minWordCount: number;
      maxWordCount: number;
      retentionDays: number;
      orphanGraceMinutes: number;
      staleJobTimeoutMinutes: number;
    };
    errors: string[];
  } => {
    const errors: string[] = [];
    const maxBytesLimit = loadedConfig?.multipartTransportMaxBytes ?? 15_728_640;

    const maxUploadBytes = parseStrictInt(formValues.maxUploadBytes);
    const minWordCount = parseStrictInt(formValues.minWordCount);
    const maxWordCount = parseStrictInt(formValues.maxWordCount);
    const retentionDays = parseStrictInt(formValues.retentionDays);
    const orphanGraceMinutes = parseStrictInt(formValues.orphanGraceMinutes);
    const staleJobTimeoutMinutes = parseStrictInt(
      formValues.staleJobTimeoutMinutes
    );

    if (
      maxUploadBytes === null ||
      maxUploadBytes < 1024 ||
      maxUploadBytes > maxBytesLimit
    ) {
      errors.push(
        `Max upload size must be between 1024 and ${maxBytesLimit} bytes.`
      );
    }
    if (minWordCount === null || minWordCount < 1 || minWordCount > 10_000) {
      errors.push("Minimum word count must be between 1 and 10000 words.");
    }
    if (maxWordCount === null || maxWordCount < 2 || maxWordCount > 500_000) {
      errors.push("Maximum word count must be between 2 and 500000 words.");
    }
    if (
      minWordCount !== null &&
      maxWordCount !== null &&
      minWordCount >= maxWordCount
    ) {
      errors.push(
        "Minimum word count must be strictly less than maximum word count."
      );
    }
    if (retentionDays === null || retentionDays < 1 || retentionDays > 3650) {
      errors.push("Retention days must be between 1 and 3650 days.");
    }
    if (
      orphanGraceMinutes === null ||
      orphanGraceMinutes < 1 ||
      orphanGraceMinutes > 10_080
    ) {
      errors.push(
        "Orphan grace period must be between 1 and 10080 minutes."
      );
    }
    if (
      staleJobTimeoutMinutes === null ||
      staleJobTimeoutMinutes < 1 ||
      staleJobTimeoutMinutes > 1440
    ) {
      errors.push(
        "Stale job timeout must be between 1 and 1440 minutes."
      );
    }

    if (
      errors.length > 0 ||
      maxUploadBytes === null ||
      minWordCount === null ||
      maxWordCount === null ||
      retentionDays === null ||
      orphanGraceMinutes === null ||
      staleJobTimeoutMinutes === null
    ) {
      return { errors };
    }

    return {
      errors: [],
      validPayload: {
        maxUploadBytes,
        minWordCount,
        maxWordCount,
        retentionDays,
        orphanGraceMinutes,
        staleJobTimeoutMinutes
      }
    };
  };

  const handleSave = async (e: FormEvent) => {
    e.preventDefault();
    if (savingLockRef.current || saving || !loadedConfig) {
      return;
    }

    setValidationErrors([]);
    setSaveError(null);
    setSaveSuccess(null);

    const check = validateBeforeSave();
    if (check.errors.length > 0 || !check.validPayload) {
      setValidationErrors(check.errors);
      return;
    }

    savingLockRef.current = true;
    setSaving(true);
    try {
      const updated = await updateAdminConfig(check.validPayload);
      setLoadedConfig(updated);
      setFormValues(toFormValues(updated));
      setSaveSuccess(
        "Runtime configuration updated immediately in memory. Updates to retention apply to newly uploaded documents only."
      );
    } catch (err) {
      if (err instanceof ApiClientError) {
        setSaveError(err.message);
        if (err.details && Object.keys(err.details).length > 0) {
          setValidationErrors(
            Object.entries(err.details).map(
              ([field, msg]) => `${field}: ${String(msg)}`
            )
          );
        }
      } else {
        setSaveError("Failed to save runtime configuration. Please try again.");
      }
    } finally {
      savingLockRef.current = false;
      setSaving(false);
    }
  };

  return (
    <section
      className="vtg-card vtg-card-wide"
      aria-labelledby="admin-config-heading"
    >
      <div className="vtg-report-header">
        <div>
          <h1 id="admin-config-heading">Runtime Configuration</h1>
          <p className="vtg-subtitle">
            Inspect and adjust operational upload, word-count, retention,
            orphan-cleanup, and stale-job thresholds.
          </p>
        </div>
        <div className="vtg-actions">
          <button
            type="button"
            className="vtg-btn-secondary"
            disabled={loading || saving}
            onClick={() => void loadConfig()}
          >
            Reload
          </button>
        </div>
      </div>

      <div className="vtg-notice" role="note">
        <strong>Persistence Scope:</strong> Configuration updates apply
        immediately in memory and{" "}
        <strong>reset to application.yml defaults on backend restart</strong>.
        Retention-day updates affect newly uploaded documents only without
        altering existing expiration timestamps.
      </div>

      {loading ? (
        <div className="vtg-notice vtg-section-gap" role="status" aria-busy="true">
          Loading runtime configuration...
        </div>
      ) : loadError ? (
        <div className="vtg-alert-error vtg-section-gap" role="alert">
          <p className="vtg-alert-text">{loadError}</p>
          <div className="vtg-actions">
            <button
              type="button"
              className="vtg-btn-primary vtg-btn-sm"
              onClick={() => void loadConfig()}
            >
              Retry
            </button>
          </div>
        </div>
      ) : (
        loadedConfig && (
          <>
            <dl className="vtg-detail-grid vtg-section-gap">
              <div className="vtg-detail-item">
                <dt>Persistence Mode</dt>
                <dd>
                  <code>{loadedConfig.persistenceMode}</code>
                </dd>
              </div>
              <div className="vtg-detail-item">
                <dt>Spring Multipart Transport Limit</dt>
                <dd>{loadedConfig.multipartTransportMaxBytes} bytes</dd>
              </div>
              <div className="vtg-detail-item">
                <dt>Maximum Filename Length</dt>
                <dd>{loadedConfig.maxFilenameLength} characters</dd>
              </div>
            </dl>

            {validationErrors.length > 0 && (
              <div className="vtg-alert-error" role="alert">
                {validationErrors.map((msg) => (
                  <p key={msg} className="vtg-alert-text">
                    {msg}
                  </p>
                ))}
              </div>
            )}

            {saveError && (
              <div className="vtg-alert-error" role="alert">
                {saveError}
              </div>
            )}

            {saveSuccess && (
              <div className="vtg-alert-success" role="status">
                {saveSuccess}
              </div>
            )}

            <form onSubmit={handleSave} className="vtg-form" noValidate>
              <div className="vtg-report-sections">
                <div className="vtg-field">
                  <label htmlFor="cfg-max-upload">
                    Max Upload Size (bytes)
                  </label>
                  <input
                    id="cfg-max-upload"
                    type="number"
                    value={formValues.maxUploadBytes}
                    disabled={saving}
                    onChange={(e) =>
                      setFormValues((p) => ({
                        ...p,
                        maxUploadBytes: e.target.value
                      }))
                    }
                  />
                  <span className="vtg-hint">
                    1,024 to {loadedConfig.multipartTransportMaxBytes} bytes
                  </span>
                </div>

                <div className="vtg-field">
                  <label htmlFor="cfg-retention-days">
                    Document Retention Days (New Uploads)
                  </label>
                  <input
                    id="cfg-retention-days"
                    type="number"
                    value={formValues.retentionDays}
                    disabled={saving}
                    onChange={(e) =>
                      setFormValues((p) => ({
                        ...p,
                        retentionDays: e.target.value
                      }))
                    }
                  />
                  <span className="vtg-hint">1 to 3,650 days</span>
                </div>

                <div className="vtg-field">
                  <label htmlFor="cfg-min-words">Minimum Word Count</label>
                  <input
                    id="cfg-min-words"
                    type="number"
                    value={formValues.minWordCount}
                    disabled={saving}
                    onChange={(e) =>
                      setFormValues((p) => ({
                        ...p,
                        minWordCount: e.target.value
                      }))
                    }
                  />
                  <span className="vtg-hint">
                    1 to 10,000 words (must be less than max word count)
                  </span>
                </div>

                <div className="vtg-field">
                  <label htmlFor="cfg-max-words">Maximum Word Count</label>
                  <input
                    id="cfg-max-words"
                    type="number"
                    value={formValues.maxWordCount}
                    disabled={saving}
                    onChange={(e) =>
                      setFormValues((p) => ({
                        ...p,
                        maxWordCount: e.target.value
                      }))
                    }
                  />
                  <span className="vtg-hint">2 to 500,000 words</span>
                </div>

                <div className="vtg-field">
                  <label htmlFor="cfg-orphan-grace">
                    Orphan File Grace Period (minutes)
                  </label>
                  <input
                    id="cfg-orphan-grace"
                    type="number"
                    value={formValues.orphanGraceMinutes}
                    disabled={saving}
                    onChange={(e) =>
                      setFormValues((p) => ({
                        ...p,
                        orphanGraceMinutes: e.target.value
                      }))
                    }
                  />
                  <span className="vtg-hint">1 to 10,080 minutes</span>
                </div>

                <div className="vtg-field">
                  <label htmlFor="cfg-stale-timeout">
                    Stale Job Timeout (minutes)
                  </label>
                  <input
                    id="cfg-stale-timeout"
                    type="number"
                    value={formValues.staleJobTimeoutMinutes}
                    disabled={saving}
                    onChange={(e) =>
                      setFormValues((p) => ({
                        ...p,
                        staleJobTimeoutMinutes: e.target.value
                      }))
                    }
                  />
                  <span className="vtg-hint">1 to 1,440 minutes</span>
                </div>
              </div>

              <div className="vtg-actions">
                <button
                  type="submit"
                  className="vtg-btn-primary"
                  disabled={saving}
                >
                  {saving ? "Saving Configuration..." : "Save Configuration"}
                </button>
                <button
                  type="button"
                  className="vtg-btn-secondary"
                  disabled={saving}
                  onClick={() => {
                    setValidationErrors([]);
                    setSaveError(null);
                    setSaveSuccess(null);
                    setFormValues(toFormValues(loadedConfig));
                  }}
                >
                  Reset Form
                </button>
              </div>
            </form>
          </>
        )
      )}
    </section>
  );
}
