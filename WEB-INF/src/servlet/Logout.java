package servlet;

import java.io.IOException;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * ログアウト処理用Servlet。
 *
 * Tomcat9環境のためServlet APIはjavax.servlet系を使用する。
 * ログイン中のsessionを破棄し、ログイン画面へ戻す。
 */
@WebServlet("/Logout")
public class Logout extends HttpServlet {
	private static final long serialVersionUID = 1L;

	/**
	 * ログアウト要求を受け取り、sessionを破棄してindex.jspへ遷移する。
	 */
	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		// ログインユーザー情報を含むセッションスコープを破棄する。
		HttpSession session = request.getSession();
		session.invalidate();

		// ログアウト後はログイン画面へforwardし、再ログインを促す。
		RequestDispatcher despatcher = request.getRequestDispatcher("/index.jsp");
		despatcher.forward(request, response);
	}
}
