import { useEffect, useState } from "react";

export function useReportSummary(loadSummary, userId) {
    const [report, setReport] = useState(null);

    useEffect(() => {
        if (userId == null) return undefined;
        let current = true;

        async function load() {
            try {
                const summary = await loadSummary();
                if (current) setReport({ userId, summary });
            } catch (error) {
                if (current) setReport({ userId, error });
            }
        }

        void load();
        return () => {
            current = false;
        };
    }, [loadSummary, userId]);

    return report && report.userId === userId
        ? report
        : { isLoading: userId != null };
}
