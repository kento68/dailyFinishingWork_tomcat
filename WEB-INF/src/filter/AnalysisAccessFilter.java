package filter;

import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import model.User;

/** Analysis専用の認可。既存一覧・登録の権限は変更せず、URL直入力も個人ログイン必須にする。 */
@WebFilter("/Analysis")
public class AnalysisAccessFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpSession session = ((HttpServletRequest) request).getSession(false);
        Object value = session == null ? null : session.getAttribute("loginUser");
        if (!(value instanceof User) || !((User) value).isIndividualAccount()) {
            ((HttpServletResponse) response).sendError(403, "個別担当者の名前でログインしてください。");
            return;
        }
        chain.doFilter(request, response);
    }
}
