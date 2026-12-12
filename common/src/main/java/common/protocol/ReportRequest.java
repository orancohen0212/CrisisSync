package common.protocol;

import common.enums.ReportType;

import java.io.Serializable;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Serializable request payload for {@link MessageAction#GENERATE_REPORT} and {@link MessageAction#VIEW_REPORT}.
 * Matches ReportRequest in ClassDiagram.puml.
 */
public final class ReportRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private final ReportType reportType;
    private final String targetMonth;

    public ReportRequest(ReportType reportType, String targetMonth) {
        this.reportType = Objects.requireNonNull(reportType, "reportType must not be null");
        this.targetMonth = Objects.requireNonNull(targetMonth, "targetMonth must not be null");
        YearMonth.parse(this.targetMonth);
    }

    public ReportType getReportType() {
        return reportType;
    }

    public String getTargetMonth() {
        return targetMonth;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReportRequest that)) {
            return false;
        }
        return reportType == that.reportType && Objects.equals(targetMonth, that.targetMonth);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reportType, targetMonth);
    }

    @Override
    public String toString() {
        return "ReportRequest{reportType=" + reportType + ", targetMonth='" + targetMonth + '\'' + '}';
    }
}
