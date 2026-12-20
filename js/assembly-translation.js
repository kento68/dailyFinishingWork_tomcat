/*
 * 仕上げ日報 作業者向け翻訳補助機能。
 * dailyMoldingWork と同じ考え方で、日本語/ベトナム語の表示だけを切り替える。
 * 注意点：input/select の value、name、Servlet へ送信する parameter は変更しない。
 */
(function() {
    "use strict";

    const STORAGE_KEY = "dailyAssemblyWork.language";
    const LANGUAGE_JA = "ja";
    const LANGUAGE_VI = "vi";
    let fallbackLanguage = LANGUAGE_JA;

    /*
     * 画面上の固定文言をベトナム語へ置き換える辞書。
     * DBから取得した作業者名、品番、品名、備考などの業務データは辞書に入れず、表示値を勝手に変えない。
     */
    const jaToVi = {
        "Dịch văn bản": "Dịch văn bản",
        "翻訳": "翻訳",
        "ﾛｸﾞｲﾝ中": "Đang đăng nhập",
        "仕上げ日報一覧": "Danh sách báo cáo hoàn thiện",
        "検索": "Tìm kiếm",
        "新規作成": "Tạo mới",
        "一覧更新": "Cập nhật danh sách",
        "更新": "Cập nhật",
        "削除": "Xóa",
        "CSV": "CSV",
        "Logout": "Đăng xuất",
        "戻る": "Quay lại",
        "登録": "Đăng ký",
        "一時保存": "Lưu tạm",
        "【必須】": "[Bắt buộc]",
        "表示する仕上げ日報がありません。": "Không có báo cáo hoàn thiện để hiển thị.",

        "状態": "Trạng thái",
        "手配番号": "Số sắp xếp",
        "作業実績日": "Ngày làm việc",
        "作業担当者": "Người phụ trách",
        "日勤夜勤区分": "Phân chia ca ngày/đêm",
        "品番": "Mã sản phẩm",
        "品名": "Tên sản phẩm",
        "備考": "Ghi chú",
        "操作項目": "Thao tác",
        "承認": "Phê duyệt",
        "未承認": "Chưa phê duyệt",
        "未完了": "Chưa hoàn tất",

        "① 基本情報": "① Thông tin cơ bản",
        "作業日・担当者・手配番号・品番など、日報の基本情報を入力します。": "Nhập thông tin cơ bản của báo cáo như ngày làm, người phụ trách, số sắp xếp và mã sản phẩm.",
        "作業実績日　:": "Ngày làm việc:",
        "作業担当者　:": "Người phụ trách:",
        "昼夜勤区分:": "Phân chia ca ngày/đêm:",
        "日勤": "Ca ngày",
        "昼勤": "Ca ngày",
        "夜勤": "Ca đêm",
        "手配番号　　:": "Số sắp xếp:",
        "品番:": "Mã sản phẩm:",
        "品名:": "Tên sản phẩm:",
        "生産予定数　:": "Số lượng kế hoạch:",
        "出来高数　　:": "Số lượng hoàn thành:",
        "目標作業時間:": "Thời gian mục tiêu:",
        "品番を選択してください": "Chọn mã sản phẩm",
        "品名を選択してください": "Chọn tên sản phẩm",

        "② 始業点検": "② Kiểm tra đầu ca",
        "作業開始前の始業点検結果と点検者を入力します。": "Nhập kết quả kiểm tra đầu ca và người kiểm tra trước khi bắt đầu công việc.",
        "点検内容": "Nội dung kiểm tra",
        "始業点検　治具：汚れ、破損等が無き事": "Kiểm tra đầu ca, đồ gá: không bẩn, không hư hỏng.",
        "始業点検:": "Kiểm tra đầu ca:",
        "点検者:": "Người kiểm tra:",
        "点検": "Kiểm tra",

        "③ 作業時間": "③ Thời gian làm việc",
        "段取・作業・片付け・初物終物検査の開始時刻と終了時刻を入力します。時間数は自動計算項目です。": "Nhập thời gian bắt đầu và kết thúc của chuẩn bị, làm việc, dọn dẹp và kiểm tra đầu/cuối. Số giờ được tự động tính.",
        "段取時間": "Thời gian chuẩn bị",
        "段取時間　　:": "Thời gian chuẩn bị:",
        "段取開始時刻:": "Bắt đầu chuẩn bị:",
        "段取終了時刻:": "Kết thúc chuẩn bị:",
        "作業時間": "Thời gian làm việc",
        "作業時間　　:": "Thời gian làm việc:",
        "作業開始時刻:": "Bắt đầu làm việc:",
        "作業終了時刻:": "Kết thúc làm việc:",
        "片付け時間": "Thời gian dọn dẹp",
        "片付け時間　:": "Thời gian dọn dẹp:",
        "片付開始時刻:": "Bắt đầu dọn dẹp:",
        "片付終了時刻:": "Kết thúc dọn dẹp:",
        "初物・終物検査時間": "Thời gian kiểm tra đầu/cuối",
        "初物・終物検査時間1:": "Thời gian kiểm tra 1:",
        "初物・終物検査時間2:": "Thời gian kiểm tra 2:",
        "初物・終物検査時間3:": "Thời gian kiểm tra 3:",
        "初物 開始時刻1:": "Bắt đầu kiểm tra 1:",
        "初物 終了時刻1:": "Kết thúc kiểm tra 1:",
        "初物 開始時刻2:": "Bắt đầu kiểm tra 2:",
        "初物 終了時刻2:": "Kết thúc kiểm tra 2:",
        "初物 開始時刻3:": "Bắt đầu kiểm tra 3:",
        "初物 終了時刻3:": "Kết thúc kiểm tra 3:",
        "合計時間": "Tổng thời gian",
        "合計時間:": "Tổng thời gian:",

        "④ 作業前準備": "④ Chuẩn bị trước khi làm",
        "A～Fごとの品番・品名・数量・不良内容を入力します。": "Nhập mã sản phẩm, tên sản phẩm, số lượng và nội dung lỗi cho A-F.",
        "項目／区分": "Mục / Phân loại",
        "記入タイミング": "Thời điểm ghi",
        "作業前準備": "Chuẩn bị trước khi làm",
        "部品名": "Tên linh kiện",
        "自動入力": "Tự động nhập",
        "業務G": "Nhóm nghiệp vụ",
        "員数": "Số lượng đơn vị",
        "必要数": "Số cần thiết",
        "自動計算": "Tự động tính",
        "作業者": "Người thao tác",
        "ロットNo": "Lot No",
        "①実績数": "① Số thực tế",
        "計算使用": "Dùng để tính",
        "確認者": "Người xác nhận",
        "確認欄": "Ô xác nhận",
        "確認": "Xác nhận",

        "② 仕上げ明細": "② Chi tiết hoàn thiện",
        "A〜Fごとの良品数・不良数・仕上数・作業時間を入力します。": "Nhập số hàng tốt, số lỗi, số hoàn thiện và thời gian làm việc cho A-F.",
        "仕上げ作業": "Công việc hoàn thiện",
        "原不良": "Lỗi nguyên liệu",
        "加工不良": "Lỗi gia công",
        "不良コード1": "Mã lỗi 1",
        "不良コード2": "Mã lỗi 2",
        "不良コード3": "Mã lỗi 3",
        "不良数": "Số lỗi",
        "不良数1": "Số lỗi 1",
        "不良数2": "Số lỗi 2",
        "不良数3": "Số lỗi 3",
        "不良発生時に記入": "Ghi khi phát sinh lỗi",

        "⑥ 作業終了後": "⑥ Sau khi kết thúc công việc",
        "② 良品数": "② Số hàng tốt",
        "③ 不良数": "③ Số lỗi",
        "④ 残数": "④ Số còn lại",
        "⑤ 数量確認": "⑤ Xác nhận số lượng",
        "整合確認": "Kiểm tra khớp",
        "自動判定": "Tự động đánh giá",
        "確認者\n印": "Dấu xác nhận",

        "⑦ 初物・終物確認・備考・承認": "⑦ Kiểm tra đầu/cuối, ghi chú, phê duyệt",
        "製品外観・仕上げ仕様・梱包仕様について、初物確認・終物確認・作業者・確認者を入力します。": "Nhập kiểm tra đầu/cuối, người thao tác và người xác nhận cho ngoại quan, tiêu chuẩn hoàn thiện và tiêu chuẩn đóng gói.",
        "No": "No",
        "確認項目": "Mục kiểm tra",
        "確認内容": "Nội dung kiểm tra",
        "確認方法": "Phương pháp",
        "初物確認": "Kiểm tra đầu",
        "終物確認": "Kiểm tra cuối",
        "製品外観": "Ngoại quan sản phẩm",
        "キズ・汚れ・無き事": "Không trầy xước, không bẩn",
        "目視": "Quan sát",
        "仕上げ仕様": "Tiêu chuẩn hoàn thiện",
        "作業手順書通りであること": "Đúng theo hướng dẫn thao tác",
        "梱包仕様": "Tiêu chuẩn đóng gói",
        "作業手順書通りのこと": "Đúng theo hướng dẫn thao tác",
        "＊ 生産予定数が出来なかった場合は、管理者に報告して下さい": "＊ Nếu không đạt số lượng kế hoạch, hãy báo cho quản lý.",
        "＊ 数量が不足した場合は、管理者に打ち上げて下さい": "＊ Nếu số lượng bị thiếu, hãy báo cho quản lý.",
        "仕上げ方法は作業ポイント参照": "Cách hoàn thiện xem điểm thao tác"
    };

    const viToJa = Object.keys(jaToVi).reduce(function(map, ja) {
        const vi = jaToVi[ja];
        if (vi !== ja) {
            map[vi] = ja;
        }
        return map;
    }, {});

    /*
     * placeholder は textNode ではないため、属性値として個別に切り替える。
     * 入力済み value は触らず、案内文だけを翻訳対象にする。
     */
    const placeholderJaToVi = {
        "手配番号を入力してください": "Nhập số sắp xếp",
        "生産予定数を入力してください": "Nhập số lượng kế hoạch",
        "出来高数を入力してください": "Nhập số lượng hoàn thành",
        "目標作業時間を入力してください": "Nhập thời gian mục tiêu",
        "手配番号・作業日・担当者・品番・品名・備考で検索": "Tìm theo số sắp xếp, ngày làm, người phụ trách, mã sản phẩm, tên sản phẩm, ghi chú",
        "手配番号・作業日・担当者・日勤夜勤区分・品番・品名・備考で検索": "Tìm theo số sắp xếp, ngày làm, người phụ trách, ca ngày/đêm, mã sản phẩm, tên sản phẩm, ghi chú",
        "品番": "Mã sản phẩm",
        "品名": "Tên sản phẩm",
        "員数": "Số lượng đơn vị",
        "自動計算": "Tự động tính",
        "数量": "Số lượng",
        "例：25.01.01": "VD: 25.01.01",
        "自動判定": "Tự động đánh giá"
    };

    const placeholderViToJa = Object.keys(placeholderJaToVi).reduce(function(map, ja) {
        map[placeholderJaToVi[ja]] = ja;
        return map;
    }, {});

    // 翻訳辞書の照合用に、改行や連続スペースを1つの空白へ寄せる。
    function normalizeText(text) {
        return text.replace(/\s+/g, " ").trim();
    }

    // 日本語→ベトナム語、ベトナム語→日本語の辞書を正規化済みキーで参照できる形へ変換する。
    function buildLookupDictionary(source) {
        const lookup = {};

        Object.keys(source).forEach(function(key) {
            // JSP側では帳票の見た目調整で全角/半角スペースが混在するため、照合キーだけ正規化する。
            lookup[normalizeText(key)] = source[key];
        });

        return lookup;
    }

    // ラベル前後の余白は維持し、中央の文言だけを翻訳後の文字へ差し替える。
    function replaceKeepingSpace(text, dictionary) {
        const leading = text.match(/^\s*/)[0];
        const trailing = text.match(/\s*$/)[0];
        const normalized = normalizeText(text);
        const translated = dictionary[normalized];

        if (!translated) {
            return text;
        }

        return leading + translated + trailing;
    }

    // script/style/textarea内は処理対象外にし、コードや入力済み文章を書き換えない。
    function shouldSkipNode(node) {
        const parent = node.parentElement;
        if (!parent) {
            return true;
        }

        const tagName = parent.tagName;
        return tagName === "SCRIPT" || tagName === "STYLE" || tagName === "TEXTAREA";
    }

    // 画面上のテキストノードを走査し、辞書に登録された固定文言だけを翻訳する。
    function translateTextNodes(dictionary) {
        const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
            acceptNode: function(node) {
                if (shouldSkipNode(node) || normalizeText(node.nodeValue) === "") {
                    return NodeFilter.FILTER_REJECT;
                }
                return NodeFilter.FILTER_ACCEPT;
            }
        });

        const nodes = [];
        while (walker.nextNode()) {
            nodes.push(walker.currentNode);
        }

        nodes.forEach(function(node) {
            node.nodeValue = replaceKeepingSpace(node.nodeValue, dictionary);
        });
    }

    // placeholder属性はテキストノードではないため、入力欄ごとに属性値だけを翻訳する。
    function translatePlaceholders(dictionary) {
        document.querySelectorAll("input[placeholder], textarea[placeholder]").forEach(function(element) {
            const translated = dictionary[element.placeholder];
            if (translated) {
                element.placeholder = translated;
            }
        });
    }

    // 現在の表示言語に合わせて翻訳ボタンの表示と押下状態を更新する。
    function updateButton(language) {
        const button = document.getElementById("toggle-language-btn");
        const label = button ? button.querySelector(".translation-label") : null;

        if (!button || !label) {
            return;
        }

        label.textContent = language === LANGUAGE_JA ? "Dịch văn bản" : "翻訳";
        button.setAttribute("aria-pressed", String(language === LANGUAGE_VI));
    }

    function getStoredLanguage() {
        // ------------------------------------------------------------
        // 処理概要：翻訳状態を安全に取得する
        // 目的　　：タブレット端末でsessionStorageが制限されても翻訳ボタンを動作させる
        // 注意点　：ブラウザ側で保存できない場合はメモリ上の状態で切り替える
        // ------------------------------------------------------------
        try {
            return sessionStorage.getItem(STORAGE_KEY) || fallbackLanguage;
        } catch (error) {
            return fallbackLanguage;
        }
    }

    function setStoredLanguage(language) {
        // 翻訳状態を保存する。保存できない環境でも画面内の切替状態は保持する。
        fallbackLanguage = language;

        try {
            sessionStorage.setItem(STORAGE_KEY, language);
        } catch (error) {
            // sessionStorageが使えない端末では何もしない。
        }
    }

    // 指定言語を画面全体へ適用し、次回表示でも同じ言語になるよう状態を保存する。
    function applyLanguage(language) {
        const textDictionary = buildLookupDictionary(language === LANGUAGE_VI ? jaToVi : viToJa);
        const placeholderDictionary = language === LANGUAGE_VI ? placeholderJaToVi : placeholderViToJa;

        translateTextNodes(textDictionary);
        translatePlaceholders(placeholderDictionary);
        updateButton(language);
        document.documentElement.lang = language;
        setStoredLanguage(language);
    }

    /*
     * 翻訳ボタンから呼び出す公開関数。
     * JSP側の既存onclickに合わせ、windowへ公開する。
     */
    window.toggleLanguage = function() {
        const current = getStoredLanguage();
        const next = current === LANGUAGE_JA ? LANGUAGE_VI : LANGUAGE_JA;
        applyLanguage(next);
    };

    document.addEventListener("DOMContentLoaded", function() {
        const button = document.getElementById("toggle-language-btn");
        const savedLanguage = getStoredLanguage();

        if (button) {
            button.addEventListener("click", function(event) {
                event.preventDefault();
                window.toggleLanguage();
            });
        }

        updateButton(savedLanguage);

        if (savedLanguage === LANGUAGE_VI) {
            applyLanguage(LANGUAGE_VI);
        }
    });
})();
