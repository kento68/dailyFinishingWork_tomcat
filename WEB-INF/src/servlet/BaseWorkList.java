package servlet;

import java.io.IOException;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import dao.BaseWorkDAO;
import model.BaseWorkInfo;

/*
 * 製品情報マスタ一覧用Servlet。
 * 一覧表示、検索、削除、CSV出力の入口として動作し、DB処理はBaseWorkDAOへ集約する。
 */
@WebServlet("/BaseWorkList")
public class BaseWorkList extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int DEFAULT_PAGE = 1;

    private BaseWorkDAO dao = new BaseWorkDAO();

    // ------------------------------------------------------------
    // 処理概要：一覧画面から渡されるIDを数値へ変換する
    // 目的　　：URL直接変更などで不正なIDが渡された場合に実行時エラーを防止する
    // 注意点　：不正値は0として扱い、呼び出し側で処理を中止する
    // ------------------------------------------------------------
    private int parseId(String id) {
        if (id == null || id.trim().equals("")) {
            return 0;
        }

        try {
            return Integer.parseInt(id.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // 表示件数はdailyMoldingWorkと同じく25/50/100のみ許可し、不正値は25件に戻す。
    private int parsePageSize(String value) {
        int pageSize = parseId(value);

        if (pageSize == 50 || pageSize == 100) {
            return pageSize;
        }

        return DEFAULT_PAGE_SIZE;
    }

    // ページ番号は1以上で扱う。URL直接変更などの不正値は1ページ目へ戻す。
    private int parsePage(String value) {
        int page = parseId(value);
        return page > 0 ? page : DEFAULT_PAGE;
    }

    // 検索条件はnullを空文字にし、前後スペースを除去する。
    private String getSearchKeyword(HttpServletRequest request) {
        String searchKeyword = request.getParameter("searchKeyword");

        if (searchKeyword == null) {
            return "";
        }

        return searchKeyword.trim();
    }

    // 削除・CSV後も検索条件、ページ番号、表示件数を維持して一覧へ戻るためのURLを作成する。
    private String buildListRedirectUrl(HttpServletRequest request) throws IOException {
        StringBuilder url = new StringBuilder();
        url.append(request.getContextPath()).append("/BaseWorkList");
        url.append("?searchKeyword=").append(java.net.URLEncoder.encode(getSearchKeyword(request), "UTF-8"));
        url.append("&page=").append(parsePage(request.getParameter("page")));
        url.append("&pageSize=").append(parsePageSize(request.getParameter("pageSize")));
        return url.toString();
    }

    // ------------------------------------------------------------
    // 処理概要：製品情報マスタ一覧をページング条件付きで取得し、JSPへ渡す
    // 目的　　：初期表示25件、検索中のページ移動、削除/CSV後の条件維持を一箇所で管理する
    // 注意点　：一覧へ渡す件数自体を絞り、画面再表示時の負荷を抑える
    // ------------------------------------------------------------
    private void setPagedListAttributes(HttpServletRequest request, BaseWorkDAO productComponentDao) {
        String searchKeyword = getSearchKeyword(request);
        int pageSize = parsePageSize(request.getParameter("pageSize"));
        int currentPage = parsePage(request.getParameter("page"));

        int totalCount = searchKeyword.equals("")
                ? productComponentDao.countAll()
                : productComponentDao.countSearch(searchKeyword);

        int totalPages = Math.max(1, (int) Math.ceil((double) totalCount / pageSize));

        if (currentPage > totalPages) {
            currentPage = totalPages;
        }

        int offset = (currentPage - 1) * pageSize;

        List<BaseWorkInfo> baseworklist = searchKeyword.equals("")
                ? productComponentDao.findPage(pageSize, offset)
                : productComponentDao.searchPage(searchKeyword, pageSize, offset);

        request.setAttribute("baseworklist", baseworklist);
        request.setAttribute("searchKeyword", searchKeyword);
        request.setAttribute("pageSize", pageSize);
        request.setAttribute("currentPage", currentPage);
        request.setAttribute("totalPages", totalPages);
        request.setAttribute("totalCount", totalCount);
    }

    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        /* GETは一覧表示、単票CSV出力、単票削除を扱う。 */
        String action = request.getParameter("action");
        String id = request.getParameter("id");

        System.out.println("DEBUG  : doGetaction = " + action);

        if ("download".equals(action)) {
            /* 代表IDから同じ品番・品名のグループをCSV出力する。 */
            int productId = parseId(id);
            HttpSession session = request.getSession();

            if (productId > 0) {
                dao.downloadOne(productId);
                session.setAttribute("msg", "1件ダウンロードしました。");
            } else {
                session.setAttribute("err", "CSV出力対象を確認できませんでした。");
            }

            response.sendRedirect(buildListRedirectUrl(request));
            return;
        }

        if ("delete".equals(action)) {
            /* 代表IDから同じ品番・品名のグループ全体を削除する。 */
            int productId = parseId(id);
            if (productId > 0) {
                dao.deleteGroupByRepresentativeId(productId);
                HttpSession session = request.getSession();
                session.setAttribute("msg", "1件削除しました。");
            } else {
                HttpSession session = request.getSession();
                session.setAttribute("err", "削除対象を確認できませんでした。");
            }

            response.sendRedirect(buildListRedirectUrl(request));
            return;
        }

        showList(request, response);
    }

    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        /* POSTはボタン操作ごとに、画面遷移・一括処理・検索を切り分ける。 */
        String action = request.getParameter("action");
        String[] selectedIds = request.getParameterValues("selectedIds");
        String searchKeyword = request.getParameter("searchKeyword");

        System.out.println("DEBUG  : doPostaction = " + action);

        try {
            if ("baseworkform".equals(action)) {
                /* 新規作成ボタン押下時は、空の製品情報マスタフォームを表示する。 */
                request.setAttribute("baseworkinfo", null);

                RequestDispatcher rd =
                        request.getRequestDispatcher("/WEB-INF/view/baseworkform.jsp");
                rd.forward(request, response);
                return;
            }

            if ("baseworklist".equals(action)) {
                /* 一覧へ戻る操作。現在の検索条件・表示件数に合わせてページ分だけ読み直す。 */
                showList(request, response);
                return;
            }

            if ("delete".equals(action)) {
                /* 一覧の単票削除。代表IDから対象グループ全体を削除する。 */
                String id = request.getParameter("id");
                int productId = parseId(id);

                if (productId > 0) {
                    dao.deleteGroupByRepresentativeId(productId);
                    HttpSession session = request.getSession();
                    session.setAttribute("msg", "1件削除しました。");
                } else {
                    HttpSession session = request.getSession();
                    session.setAttribute("err", "削除対象を確認できませんでした。");
                }

                response.sendRedirect(buildListRedirectUrl(request));
                return;
            }

            if ("deleteSelected".equals(action)) {
                /* チェックボックス選択分を、代表IDごとにグループ削除する。 */
                deleteSelected(selectedIds);

                HttpSession session = request.getSession();
                session.setAttribute("msg", getSelectedCount(selectedIds) + "件削除しました。");
                response.sendRedirect(buildListRedirectUrl(request));
                return;
            }

            if ("downloadSelected".equals(action)) {
                /* チェックボックス選択分を、選択グループまとめてCSV出力する。 */
                dao.downloadSelected(selectedIds);

                HttpSession session = request.getSession();
                session.setAttribute("msg", getSelectedCount(selectedIds) + "件ダウンロードしました。");
                response.sendRedirect(buildListRedirectUrl(request));
                return;
            }

            /* 検索欄が空でも入力ありでも、表示件数・ページ番号に合わせて必要件数だけ表示する。 */
            showList(request, response);

        } catch (Exception e) {
            e.printStackTrace();
            request.setAttribute("err", "処理中にエラーが発生しました。");
            showList(request, response);
        }
    }

    /* 一覧JSPへのforwardを1か所にまとめ、各分岐の戻り先を統一する。 */
    private void showList(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        setPagedListAttributes(request, dao);

        RequestDispatcher rd =
                request.getRequestDispatcher("/WEB-INF/view/baseworklist.jsp");
        rd.forward(request, response);
    }

    /* 選択削除の共通処理。無効なIDはログ出力して処理を継続する。 */
    private void deleteSelected(String[] selectedIds) {
        if (selectedIds == null) {
            return;
        }

        for (String idStr : selectedIds) {
            try {
                int id = Integer.parseInt(idStr);
                System.out.println("RUN  : factory_part_master.parts deleteOne実行 id = " + id);
                dao.deleteGroupByRepresentativeId(id);
            } catch (NumberFormatException e) {
                System.err.println("ERROR : ID変換エラー = " + idStr);
            }
        }
    }

    /* メッセージ表示用に、未選択時も0件として数えられるようにする。 */
    private int getSelectedCount(String[] selectedIds) {
        return selectedIds == null ? 0 : selectedIds.length;
    }
}
