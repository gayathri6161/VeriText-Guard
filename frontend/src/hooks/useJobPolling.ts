import { useCallback, useEffect, useRef, useState } from "react";
import { getJobStatus } from "../services/analysisService";
import { ApiClientError } from "../services/apiClient";
import { getDocumentDetail } from "../services/documentService";
import type { ProcessingJob } from "../types/analysis";
import type { DocumentDetail } from "../types/document";

export const DEFAULT_JOB_POLL_INTERVAL_MS = 3000;

export interface JobFatalError {
  status: number;
  errorCode: string;
  message: string;
}

export interface UseJobPollingOptions {
  intervalMs?: number;
}

export interface UseJobPollingResult {
  job: ProcessingJob | null;
  documentDetail: DocumentDetail | null;
  loading: boolean;
  fatalError: JobFatalError | null;
  pollingWarning: string | null;
  isPolling: boolean;
  isTabHidden: boolean;
  refreshNow: () => void;
}

function isTerminalStatus(status: ProcessingJob["jobStatus"]): boolean {
  return status === "COMPLETED" || status === "FAILED";
}

function isFatalHttpStatus(status: number): boolean {
  return status === 401 || status === 403 || status === 404;
}

export function useJobPolling(
  jobId: string,
  options: UseJobPollingOptions = {}
): UseJobPollingResult {
  const intervalMs = options.intervalMs ?? DEFAULT_JOB_POLL_INTERVAL_MS;

  const [job, setJob] = useState<ProcessingJob | null>(null);
  const [documentDetail, setDocumentDetail] = useState<DocumentDetail | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [fatalError, setFatalError] = useState<JobFatalError | null>(null);
  const [pollingWarning, setPollingWarning] = useState<string | null>(null);
  const [isPolling, setIsPolling] = useState<boolean>(false);
  const [isTabHidden, setIsTabHidden] = useState<boolean>(() =>
    typeof document !== "undefined" ? document.visibilityState === "hidden" : false
  );

  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const inFlightRef = useRef<boolean>(false);
  const stoppedRef = useRef<boolean>(false);
  const generationRef = useRef<number>(0);
  const fetchedDocumentIdRef = useRef<string | null>(null);

  const clearScheduledTimer = useCallback(() => {
    if (timerRef.current !== null) {
      clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  const loadDocumentMetadataIfNeeded = useCallback(
    async (documentId: string, generation: number) => {
      if (fetchedDocumentIdRef.current === documentId) {
        return;
      }
      fetchedDocumentIdRef.current = documentId;
      try {
        const detail = await getDocumentDetail(documentId);
        if (generationRef.current === generation) {
          setDocumentDetail(detail);
        }
      } catch {
        // Metadata lookup is best-effort; job status display falls back to documentId.
      }
    },
    []
  );

  const pollOnce = useCallback(
    async (generation: number) => {
      if (stoppedRef.current || inFlightRef.current || generationRef.current !== generation) {
        return;
      }
      clearScheduledTimer();
      inFlightRef.current = true;

      try {
        const nextJob = await getJobStatus(jobId);
        if (generationRef.current !== generation) {
          return;
        }

        setJob(nextJob);
        setLoading(false);
        setFatalError(null);
        setPollingWarning(null);

        void loadDocumentMetadataIfNeeded(nextJob.documentId, generation);

        if (isTerminalStatus(nextJob.jobStatus)) {
          stoppedRef.current = true;
          setIsPolling(false);
          return;
        }

        setIsPolling(true);
        const tabHidden =
          typeof document !== "undefined" && document.visibilityState === "hidden";
        if (!tabHidden && !stoppedRef.current) {
          timerRef.current = setTimeout(() => {
            void pollOnce(generation);
          }, intervalMs);
        }
      } catch (err) {
        if (generationRef.current !== generation) {
          return;
        }

        setLoading(false);

        if (err instanceof ApiClientError && isFatalHttpStatus(err.status)) {
          stoppedRef.current = true;
          setIsPolling(false);
          setPollingWarning(null);
          setFatalError({
            status: err.status,
            errorCode: err.errorCode,
            message: err.message
          });
          return;
        }

        const warningText =
          err instanceof ApiClientError
            ? `${err.message} Retrying automatically...`
            : "Temporary connection error while checking processing status. Retrying automatically...";
        setPollingWarning(warningText);
        setIsPolling(true);

        const tabHidden =
          typeof document !== "undefined" && document.visibilityState === "hidden";
        if (!tabHidden && !stoppedRef.current) {
          timerRef.current = setTimeout(() => {
            void pollOnce(generation);
          }, intervalMs);
        }
      } finally {
        if (generationRef.current === generation) {
          inFlightRef.current = false;
        }
      }
    },
    [clearScheduledTimer, intervalMs, jobId, loadDocumentMetadataIfNeeded]
  );

  const refreshNow = useCallback(() => {
    if (stoppedRef.current) {
      return;
    }
    void pollOnce(generationRef.current);
  }, [pollOnce]);

  useEffect(() => {
    const generation = generationRef.current + 1;
    generationRef.current = generation;
    stoppedRef.current = false;
    inFlightRef.current = false;
    fetchedDocumentIdRef.current = null;
    clearScheduledTimer();

    setJob(null);
    setDocumentDetail(null);
    setLoading(true);
    setFatalError(null);
    setPollingWarning(null);
    setIsPolling(true);

    const handleVisibilityChange = () => {
      if (generationRef.current !== generation || typeof document === "undefined") {
        return;
      }
      const hidden = document.visibilityState === "hidden";
      setIsTabHidden(hidden);
      if (hidden) {
        clearScheduledTimer();
      } else if (!stoppedRef.current && !inFlightRef.current) {
        void pollOnce(generation);
      }
    };

    if (typeof document !== "undefined") {
      document.addEventListener("visibilitychange", handleVisibilityChange);
    }

    void pollOnce(generation);

    return () => {
      generationRef.current += 1;
      stoppedRef.current = true;
      inFlightRef.current = false;
      clearScheduledTimer();
      if (typeof document !== "undefined") {
        document.removeEventListener("visibilitychange", handleVisibilityChange);
      }
    };
  }, [jobId, clearScheduledTimer, pollOnce]);

  return {
    job,
    documentDetail,
    loading,
    fatalError,
    pollingWarning,
    isPolling,
    isTabHidden,
    refreshNow
  };
}
