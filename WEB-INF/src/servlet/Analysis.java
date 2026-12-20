package servlet;

import java.io.IOException;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Collections;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AnalysisDAO;
import model.AnalysisStandard;

/** 月・年選択を検証し、承認済み仕上げ実績とExcel由来の基準値を読取専用画面へ渡す。 */
@WebServlet("/Analysis")
public class Analysis extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** GETのみで表示。DB失敗を「実績なし」と混同せず、画面へエラーを渡す。 */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        YearMonth month = parseTargetMonth(request.getParameter("month"));
        boolean annual = "annual".equals(request.getParameter("view"));
        int year = month.getYear();
        String yearValue = request.getParameter("year");
        // 年指定は前後空白・全角数字を正規化し、MySQLの日付範囲内だけを採用する。
        if (yearValue != null) {
            yearValue = java.text.Normalizer.normalize(yearValue, java.text.Normalizer.Form.NFKC).trim();
            if (yearValue.matches("[0-9]{4}")) {
                int parsedYear = Integer.parseInt(yearValue);
                if (parsedYear >= 1001 && parsedYear <= 9998) {
                    year = parsedYear;
                }
            }
        }
        request.setAttribute("annual", annual);
        request.setAttribute("targetYear", year);
        // 年月の検証後に前月・翌月リンクと見出しを作り、JSP側で未検証の入力を使わせない。
        request.setAttribute("targetMonth", month.toString());
        request.setAttribute("targetMonthLabel", month.getYear() + "年" + month.getMonthValue() + "月");
        request.setAttribute("daysInMonth", month.lengthOfMonth());
        request.setAttribute("previousMonth", month.minusMonths(1).toString());
        request.setAttribute("nextMonth", month.plusMonths(1).toString());
        // 取得前に空のコレクションを用意する。取得失敗の有無は専用のエラー属性で区別する。
        request.setAttribute("analysisRows", Collections.emptyList());
        request.setAttribute("analysisStandards", Collections.emptyMap());
        // 工程比較は独立した表示モード。参照先DB障害でも既存の仕上げ集計に影響させない。
        if ("process".equals(request.getParameter("view"))) {
            // 内訳JSONも既存の/Analysis認可フィルターを通し、別の無保護URLは追加しない。
            if ("1".equals(request.getParameter("detail"))) {
                writeProcessDetails(request, response, month);
                return;
            }
            request.setAttribute("processRows", Collections.emptyList());
            try {
                request.setAttribute("processRows", new dao.ProcessDefectDAO().find(month));
            } catch (Exception e) {
                getServletContext().log("成形・検査不良率の取得に失敗しました。", e);
                request.setAttribute("processError", true);
            }
            request.getRequestDispatcher("/WEB-INF/view/processdefects.jsp").forward(request, response);
            return;
        }
        try {
            request.setAttribute("analysisStandards", AnalysisStandard.load(
                    getServletContext().getResourceAsStream("/WEB-INF/analysis-standards.properties")));
            AnalysisDAO dao = new AnalysisDAO();
            request.setAttribute("analysisRows", annual ? dao.findAnnualAnalysis(year) : dao.findMonthlyAnalysis(month));
        } catch (Exception e) {
            System.out.println("DEBUG  : Analysis monthly load failed: " + e.getMessage());
            getServletContext().log("Analysis集計の取得に失敗しました。", e);
            request.setAttribute("analysisError", true);
        }
        // 集計結果とエラー属性を同じrequestで渡し、再検索時も選択月を保持する。
        request.getRequestDispatcher("/WEB-INF/view/analysis.jsp").forward(request, response);
    }

    /** 実在する表示行と完全一致した照合キーだけで元実績を検索する。登録値は改変しない。 */
    private void writeProcessDetails(HttpServletRequest request, HttpServletResponse response, YearMonth month)
            throws IOException {
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        try {
            dao.ProcessDefectDAO dao = new dao.ProcessDefectDAO();
            for (model.ProcessDefectRow row : dao.find(month)) {
                // パラメーターはDBから得た行のキーに照合する。未指定・改ざん・対象外の行は返さない。
                if (row.date.toString().equals(request.getParameter("date"))
                        && row.part.equals(request.getParameter("part"))
                        && row.worker.equals(request.getParameter("worker"))
                        && row.getStatusKey().equals(request.getParameter("state"))) {
                    new com.google.gson.Gson().toJson(dao.findDetails(month, row), response.getWriter());
                    return;
                }
            }
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().write("{\"error\":\"対象の実績が変わりました。画面を再表示してください。\"}");
        } catch (Exception e) {
            getServletContext().log("工程実績の内訳取得に失敗しました。", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"error\":\"内訳を取得できませんでした。時間をおいて再度お試しください。\"}");
        }
    }

    /** yyyy-MM以外と極端な年月を当月へ戻す。MySQL DATEの範囲内で前月・翌月も安全に作れるようにする。 */
    public static YearMonth parseTargetMonth(String value) {
        if (value != null) {
            value = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC).trim();
        }
        if (value != null && value.matches("[0-9]{4}-[0-9]{2}")) {
            try {
                YearMonth month = YearMonth.parse(value);
                // 前月・翌月への移動を含めてもMySQL DATEの有効年を超えない範囲に限定する。
                if (month.getYear() >= 1001 && month.getYear() <= 9998) {
                    return month;
                }
            } catch (DateTimeParseException e) {
                // 月13などの不正値は下の当月へ戻す処理に統一する。
            }
        }
        return YearMonth.now();
    }
}
