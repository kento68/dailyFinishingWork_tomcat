package servlet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import dao.BaseWorkGDAO;
import dao.FinishingInfoDAO;
import dao.BaseWorkDAO;
import dao.UserDAO;
import model.BaseWorkGInfo;
import model.FinishingInfo;
import model.BaseWorkInfo;
import model.UserInfo;

/*
 * 仕上げ日報一覧用Servlet。
 * 一覧表示、検索、削除、CSV出力を受け付け、詳細なDB処理はDAOへ委譲する。
 */
@WebServlet("/BaseWorkGList")
public class BaseWorkGList extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int DEFAULT_PAGE = 1;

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

    // 一覧の表示件数は25/50/100だけ許可し、不正値や未指定は25件に戻す。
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

    // 検索条件は前後スペースを除去し、nullを空文字へ統一する。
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
        url.append(request.getContextPath()).append("/BaseWorkGList");
        url.append("?searchKeyword=").append(java.net.URLEncoder.encode(getSearchKeyword(request), "UTF-8"));
        url.append("&page=").append(parsePage(request.getParameter("page")));
        url.append("&pageSize=").append(parsePageSize(request.getParameter("pageSize")));
        return url.toString();
    }

    // ------------------------------------------------------------
    // 処理概要：仕上げ日報一覧をページング条件付きで取得し、JSPへ渡す
    // 目的　　：初期表示25件、検索中のページ移動、削除/CSV後の条件維持を一箇所で管理する
    // 注意点　：一覧へ渡す件数自体を絞り、画面再表示時の負荷を抑える
    // ------------------------------------------------------------
    private void setPagedListAttributes(HttpServletRequest request, BaseWorkGDAO baseWorkDao) {
        String searchKeyword = getSearchKeyword(request);
        int pageSize = parsePageSize(request.getParameter("pageSize"));
        int currentPage = parsePage(request.getParameter("page"));

        int totalCount = searchKeyword.equals("")
                ? baseWorkDao.countAll()
                : baseWorkDao.countSearch(searchKeyword);

        int totalPages = Math.max(1, (int) Math.ceil((double) totalCount / pageSize));

        if (currentPage > totalPages) {
            currentPage = totalPages;
        }

        int offset = (currentPage - 1) * pageSize;

        List<BaseWorkGInfo> baseworkinfolist = searchKeyword.equals("")
                ? baseWorkDao.findPage(pageSize, offset)
                : baseWorkDao.searchPage(searchKeyword, pageSize, offset);

        request.setAttribute("baseworkinfolist", baseworkinfolist);
        request.setAttribute("searchKeyword", searchKeyword);
        request.setAttribute("pageSize", pageSize);
        request.setAttribute("currentPage", currentPage);
        request.setAttribute("totalPages", totalPages);
        request.setAttribute("totalCount", totalCount);
    }

    // ------------------------------------------------------------
    // 処理概要：仕上げ日報一覧の表示と単票CSV出力を処理する
    // 目的　　：GETで開く一覧画面の初期表示、ページ移動、CSV出力後の条件維持を行う
    // 注意点　：DAOはリクエストごとに生成し、同時操作時にDB接続状態を共有しない
    // ------------------------------------------------------------
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        // 更新後の一覧表示が重なっても、他リクエストの接続を閉じないようDAOをリクエストごとに分離する。
        BaseWorkGDAO dao = new BaseWorkGDAO();

        /* 一覧画面のGETは、通常表示と単票CSV出力だけを扱う。 */
        String action = request.getParameter("action");

        System.out.println("DEBUG  : doGetaction = " + action);

        try {
            if ("download".equals(action) || "download2".equals(action)) {
                /* CSV作成の実処理はDAOへ集約し、Servletは対象IDの受け渡しだけにする。 */
                System.out.println("RUN  : downloadOne実行");
                int id = parseId(request.getParameter("id"));

                HttpSession session = request.getSession();

                if (id > 0) {
                    try {
                        boolean downloaded = dao.downloadOne(id);

                        if (downloaded) {
                            session.setAttribute("msg", "CSVを出力しました。");
                        } else {
                            session.setAttribute("err", "CSV出力できませんでした。対象が承認済みか確認してください。");
                        }
                    } catch (IOException e) {
                        // CSVファイル作成に失敗した場合でも、一覧データを空にせず通常の一覧へ戻す。
                        e.printStackTrace();
                        session.setAttribute("err", "CSV出力中にエラーが発生しました。出力先フォルダまたはファイルの使用状態を確認してください。");
                    }
                } else {
                    session.setAttribute("err", "CSV出力対象を確認できませんでした。");
                }

                response.sendRedirect(buildListRedirectUrl(request));
                return;
            }

            /* 通常表示はページング条件付きで必要件数だけ取得してJSPへ渡す。 */
            setPagedListAttributes(request, dao);

        } catch (Exception e) {
            e.printStackTrace();
            request.setAttribute("errorMessage", "一覧処理中にエラーが発生しました。管理者に連絡してください。");
            request.setAttribute("baseworkinfolist", new ArrayList<BaseWorkGInfo>());
        }

        RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/baseworkglist.jsp");
        rd.forward(request, response);
    }

    // ------------------------------------------------------------
    // 処理概要：仕上げ日報一覧のボタン操作を処理する
    // 目的　　：新規作成、マスタ画面遷移、削除、選択CSV、検索をactionごとに振り分ける
    // 注意点　：削除/CSV後は検索条件、ページ番号、表示件数を維持して一覧へ戻す
    // ------------------------------------------------------------
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        /* POSTでは一覧画面のボタン操作ごとに必要なDAOへ処理を振り分ける。 */
        BaseWorkGDAO baseWorkDao = new BaseWorkGDAO();
        FinishingInfoDAO finishingInfoDAO = new FinishingInfoDAO();
        BaseWorkDAO productComponentDAO = new BaseWorkDAO();
        UserDAO userDAO = new UserDAO();

        String jspPath = "/WEB-INF/view/baseworkglist.jsp";
        String action = request.getParameter("action");
        String[] selectedIds = request.getParameterValues("selectedIds");
        String searchKeyword = request.getParameter("searchKeyword");

        System.out.println("DEBUG  : doPostaction = " + action);

        try {
            if ("baseworkgform".equals(action)) {
                /* 新規作成はBaseWorkGFormへ集約し、フォーム初期表示に必要な共通属性の設定漏れを防止する。 */
                response.sendRedirect(request.getContextPath() + "/BaseWorkGForm");
                return;

            } else if ("baseworklist".equals(action)) {
                /* 製品情報マスタ一覧への画面遷移。 */
                List<BaseWorkInfo> baseworklist = productComponentDAO.findAll();
                request.setAttribute("baseworklist", baseworklist);

                RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/baseworklist.jsp");
                rd.forward(request, response);
                return;

            } else if ("userlist".equals(action)) {
                /* 名前マスタ一覧への画面遷移。 */
                List<UserInfo> userlist = userDAO.findAll();
                request.setAttribute("userlist", userlist);

                RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/userlist.jsp");
                rd.forward(request, response);
                return;

            } else if ("delete".equals(action)) {
                /* 一覧の単票削除。親IDを指定して日報一式を削除する。 */
                String id = request.getParameter("id");
                int baseId = parseId(id);

                if (baseId > 0) {
                    baseWorkDao.deleteOne(baseId);

                    HttpSession session = request.getSession();
                    session.setAttribute("msg", "1件削除しました。");
                } else {
                    HttpSession session = request.getSession();
                    session.setAttribute("err", "削除対象を確認できませんでした。");
                }

                response.sendRedirect(buildListRedirectUrl(request));
                return;
            }

            if (selectedIds != null && selectedIds.length > 0) {
                if ("downloadSelected".equals(action)) {
                    /* チェックボックス選択分はDAO側で1件ずつ別CSVとして出力する。 */
                    System.out.println("RUN  : downloadSelected実行");

                    HttpSession session = request.getSession();

                    try {
                        baseWorkDao.downloadSelected(selectedIds);
                        session.setAttribute("msg", selectedIds.length + "件CSVを出力しました。");
                    } catch (IOException e) {
                        // CSVファイル作成に失敗した場合でも、一覧データを空にせず通常の一覧へ戻す。
                        e.printStackTrace();
                        session.setAttribute("err", "CSV出力中にエラーが発生しました。出力先フォルダまたはファイルの使用状態を確認してください。");
                    }

                    response.sendRedirect(buildListRedirectUrl(request));
                    return;
                }

                if ("deleteSelected".equals(action)) {
                    /* 複数削除では、参照順を崩さないよう子テーブルを先に削除してから親を削除する。 */
                    for (String idStr : selectedIds) {
                        try {
                            int baseId = Integer.parseInt(idStr);
                            System.out.println("RUN  : 対象baseId = " + baseId);

                            finishingInfoDAO.deleteOne(baseId);
                            baseWorkDao.deleteOne(baseId);

                        } catch (NumberFormatException e) {
                            System.err.println("ERROR : ID変換エラー = " + idStr);
                        } catch (Exception e) {
                            System.err.println("ERROR : 削除中に例外発生 = " + e.getMessage());
                            e.printStackTrace();
                        }
                    }

                    HttpSession session = request.getSession();
                    session.setAttribute("msg", selectedIds.length + "件削除しました。");
                    response.sendRedirect(buildListRedirectUrl(request));
                    return;
                }
            }

            /* 検索キーワードがある場合も、選択中の表示件数とページ番号で一覧を取得する。 */
            setPagedListAttributes(request, baseWorkDao);
            request.getRequestDispatcher(jspPath).forward(request, response);

        } catch (Exception e) {
            e.printStackTrace();
            request.setAttribute("errorMessage", "処理中にエラーが発生しました。管理者に連絡してください。");
            request.setAttribute("baseworkinfolist", new ArrayList<BaseWorkGInfo>());
            request.getRequestDispatcher(jspPath).forward(request, response);
        }
    }
}
