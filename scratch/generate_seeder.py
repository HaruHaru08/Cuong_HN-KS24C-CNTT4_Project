import json
import random

genres = [
    ("Tiên Hiệp", "tien-hiep", "Tu tiên, phi thăng, đắc đạo thành tiên, trường sinh bất lão."),
    ("Huyền Huyễn", "huyen-huyen", "Phép thuật, đấu khí, dị giới, sức mạnh siêu nhiên kỳ ảo."),
    ("Đô Thị", "do-thi", "Bối cảnh hiện đại, có thể kết hợp với dị năng hoặc tu tiên."),
    ("Khoa Huyễn", "khoa-huyen", "Khoa học viễn tưởng, không gian vũ trụ, mecha, tương lai."),
    ("Kỳ Huyễn", "ky-huyen", "Ma thuật phương Tây, kỵ sĩ, rồng, thần linh."),
    ("Võ Hiệp", "vo-hiep", "Giang hồ, võ công, ân oán tình thù, môn phái."),
    ("Hệ Thống", "he-thong", "Nhân vật chính sở hữu hệ thống hỗ trợ thăng cấp, làm nhiệm vụ."),
    ("Dị Giới", "di-gioi", "Xuyên không hoặc tái sinh ở một thế giới hoàn toàn khác."),
    ("Xuyên Không", "xuyen-khong", "Nhân vật chính đi tới một thế giới khác hoặc thời đại khác."),
    ("Trọng Sinh", "trong-sinh", "Nhân vật chính sống lại ở quá khứ hoặc một cơ thể khác."),
    ("Vô Địch Lưu", "vo-dich-luu", "Nhân vật chính sở hữu sức mạnh vô địch ngay từ đầu."),
    ("Linh Dị", "linh-di", "Ma quái, kinh dị, tâm linh, trừ tà."),
    ("Đồng Nhân", "dong-nhan", "Dựa trên cốt truyện, nhân vật của một tác phẩm có sẵn."),
    ("Lịch Sử", "lich-su", "Quân sự, chiến tranh, bối cảnh các triều đại lịch sử."),
    ("Ngôn Tình", "ngon-tinh", "Tình cảm lãng mạn, xoay quanh câu chuyện tình yêu nam nữ.")
]

novels = [
    ("Phàm Nhân Tu Tiên", "Một tiểu tử bần hàn ở một thôn quê hẻo lánh, tình cờ gia nhập một môn phái giang hồ nhỏ, trở thành một gã đệ tử ký danh. Tuy tư chất bình phàm, nhưng dựa vào nỗ lực và sự cẩn trọng cùng một chiếc bình thần bí, hắn từng bước dấn thân vào con đường tu tiên nguy hiểm, trải qua muôn vàn khó khăn để cầu trường sinh."),
    ("Bí Ẩn Chi Chủ", "Chu Minh Thụy thức dậy và thấy mình xuyên không thành Klein Moretti ở một thế giới mang phong cách Victoria pha trộn steampunk. Thế giới này ẩn chứa vô vàn bí mật về thần linh, quỷ quái và ma thuật. Thông qua các 'danh sách ma dược', cậu bắt đầu hành trình trở thành một thực thể mạnh mẽ để tìm đường về nhà."),
    ("Đại Phụng Đả Canh Nhân", "Hứa Thất An tốt nghiệp trường cảnh sát, xuyên không đến vương triều Đại Phụng. Ban đầu chỉ muốn làm một phú gia ông an nhàn, nhưng lại bị cuốn vào các vụ án kinh thiên động địa. Bằng trí thông minh và khả năng phá án, hắn từng bước trở thành truyền kỳ của Đại Phụng, vạn người kính ngưỡng."),
    ("Khấu Vấn Tiên Đạo", "Một câu chuyện tu tiên chân thực và tàn khốc. Nhân vật chính Tần Tang chỉ là một con người bình thường mang lòng khao khát trường sinh. Không có hệ thống, không có ngón tay vàng quá cường đại, hắn chỉ có thể dùng tâm trí, sự tàn nhẫn và nỗ lực phi thường để vượt qua vô số hiểm nguy trên con đường tiên đạo mịt mờ."),
    ("Vạn Tộc Chi Kiếp", "Tô Vũ sinh ra ở thời đại vạn tộc trỗi dậy xâm lăng nhân loại. Nhờ một quyển sách kỳ bí, cậu có thể nhìn thấy công pháp và kỹ năng của vạn tộc. Bằng sự quyết tâm và thiên phú bộc phát, Tô Vũ dẫn dắt nhân loại chiến đấu chống lại chư thiên vạn tộc, mở ra một kỷ nguyên mới rực rỡ."),
    ("Tiên Nghịch", "Vương Lâm là một thiếu niên bình thường, vì không cam chịu số phận nên đã bước chân vào con đường tu chân. 'Thuận vi phàm, nghịch tắc tiên', hắn trải qua sinh ly tử biệt, nỗi đau thấu tận xương tủy, một mình chống lại cả thế giới để bảo vệ những người mình yêu thương, cuối cùng đạp lên đỉnh cao của sự vĩnh hằng."),
    ("Cầu Ma", "Tô Minh lớn lên trong một bộ lạc man hoang, luôn tự hỏi bản thân mình là ai. Hành trình tu luyện của hắn là hành trình tìm kiếm sự thật, vượt qua sự thao túng của số phận. Khác với những nhân vật chính khác, con đường của Tô Minh tràn ngập sự u ám, bi thương và một chấp niệm mãnh liệt chống lại trời đất."),
    ("Ngã Dục Phong Thiên", "Mạnh Hạo, một thư sinh thi trượt nhiều lần, vô tình bị bắt lên một ngọn núi tu tiên. Từ đó, hắn bắt đầu con đường lừa gạt, vơ vét tài sản của tu chân giới bằng những chiêu trò không ai ngờ tới. Tuy nhiên, đằng sau sự hài hước là một hành trình tranh đoạt phong thiên đầy bi tráng và những trận chiến kinh thiên động địa."),
    ("Nhất Niệm Vĩnh Hằng", "Bạch Tiểu Thuần vô cùng sợ chết, luôn khao khát trường sinh bất lão. Hắn là một kẻ lắm mưu nhiều kế, thường xuyên gây ra những chuyện dở khóc dở cười cho các tông môn. Dù tính cách nhát gan, nhưng mỗi khi bạn bè gặp nguy hiểm, hắn luôn đứng ra gánh vác, cuối cùng trở thành một cường giả chân chính của thế giới."),
    ("Đấu Phá Thương Khung", "Tiêu Viêm, thiên tài tu luyện một thời bỗng trở thành phế vật, chịu sự nhục nhã vì bị từ hôn. May mắn thay, hắn đánh thức được tàn hồn của Dược lão trong chiếc nhẫn gia truyền. Bắt đầu từ đó, Tiêu Viêm từng bước thu phục Dị Hỏa, tu luyện phần quyết, đánh bại kẻ thù, lên đỉnh cao của Đấu Khí đại lục."),
    ("Vũ Động Càn Khôn", "Lâm Động, một thiếu niên xuất thân từ một phân gia nhỏ bé, tình cờ nhặt được một viên thạch phù thần bí. Từ đó, cuộc đời hắn thay đổi hoàn toàn, bước vào con đường tranh bá với các cường giả của các vương triều lớn. Hành trình của hắn đầy nhiệt huyết, bảo vệ gia tộc và tìm kiếm con đường lên đỉnh phong."),
    ("Đại Chúa Tể", "Mục Trần đến từ Bắc Linh Cảnh, mang trong mình thân phận bí ẩn. Cậu tiến vào Đại Thiên Thế Giới, nơi các vị diện giao thoa, vạn tộc mọc lên như nấm. Mục Trần từng bước tu luyện, kết giao bằng hữu, chiến đấu với Vực Ngoại Tà Tộc, viết nên truyền kỳ về một vị Đại Chúa Tể vô song trong thiên hạ."),
    ("Thế Giới Hoàn Mỹ", "Thạch Hạo sinh ra đã có Chí Tôn Cốt, nhưng bị người thân hãm hại cướp đoạt, trở thành phế nhân. Được nuôi dưỡng tại Thạch Thôn, cậu từng bước khôi phục sức mạnh, chiến đấu với vô số hung thú thái cổ và thiên tài thượng giới, độc đoán vạn cổ, để lại một truyền thuyết vang dội cả một thời đại."),
    ("Già Thiên", "Diệp Phàm cùng các bạn học tham gia họp lớp thì bị Cửu Long kéo quan tài bay tới mang đến một tinh vực xa lạ. Nơi đây là thế giới tu chân tàn khốc của Bắc Đẩu Tinh Vực. Hắn mang hoang cổ thánh thể, từng bước phá vỡ lời nguyền, chiến đấu với Thái Cổ Sinh Vật, cuối cùng trở thành Thiên Đế vô địch."),
    ("Thần Mộ", "Thần Nam sống lại từ trong Thần Ma Lăng Viên sau vạn năm. Hắn mang theo bí mật về sự diệt vong của chư thần và thần ma. Trong một thế giới mới hoàn toàn xa lạ, hắn bắt đầu hành trình tìm kiếm người yêu cũ, giải mã những ân oán từ thời viễn cổ và chiến đấu chống lại Thiên Đạo độc ác."),
    ("Trường Sinh Giới", "Tiêu Thần bị ép vào đường cùng, bất ngờ tiến vào Trường Sinh Giới - nơi truyền thuyết kể rằng thần tiên sinh sống. Nhưng nơi đây thực chất đầy rẫy dối trá, chiến tranh và giết chóc. Hắn phải chiến đấu để bảo vệ quê hương Cửu Châu trước sự xâm lược của các thế lực thần bí và khám phá bí ẩn của tổ tiên."),
    ("Bàn Long", "Lâm Lôi Ba Lỗ Khắc là một thiếu niên mang huyết mạch Long Huyết Chiến Sĩ. Nhờ tìm thấy một chiếc nhẫn điêu khắc rồng (Bàn Long), hắn được linh hồn của Thánh Đạo Sư chỉ bảo. Lâm Lôi từng bước tu luyện cả ma pháp và đấu khí, vực dậy vinh quang của gia tộc, tiến lên Thần giới và các chí cao vị diện."),
    ("Tinh Thần Biến", "Tần Vũ sinh ra không thể tập luyện nội công, nhưng dựa vào ý chí kiên cường và công pháp ngoại công khắc nghiệt, hắn đã phá vỡ giới hạn. Nhờ có Tinh Thần Lệ và công pháp Tinh Thần Biến, Tần Vũ sáng tạo ra một vũ trụ trong chính cơ thể mình, vượt qua tam giới để đến với thần giới huy hoàng."),
    ("Thôn Phệ Tinh Không", "La Phong sống trên một Trái Đất hậu tận thế bị quái thú tàn phá. Nhờ sự nỗ lực và cơ duyên, hắn trở thành một tinh thần niệm sư cường đại. Không dừng lại ở việc bảo vệ Trái Đất, La Phong vươn ra vũ trụ mênh mông, tham gia vào sự cạnh tranh tàn khốc giữa vô số chủng tộc trong vũ trụ bao la."),
    ("Mãng Hoang Kỷ", "Kỷ Ninh mắc bệnh hiểm nghèo qua đời ở thế giới hiện đại, được chuyển sinh đến Mãng Hoang thế giới - một nơi có thần ma, yêu quái và những cường giả tu tiên. Hắn tu luyện kiếm đạo siêu phàm, bảo vệ bộ lạc của mình và từng bước tiến vào vương quốc của chư thần, đối mặt với những nguy cơ từ hỗn độn."),
    ("Tuyết Ưng Lĩnh Chủ", "Đông Bá Tuyết Ưng sống tại một vùng lãnh địa hẻo lánh. Vì để cứu cha mẹ bị bắt đi, hắn điên cuồng tu luyện thương pháp, gia nhập Huyết Nhẫn Thần Đình. Hắn trở thành người bảo vệ vĩ đại nhất của nhân loại trong vũ trụ, chống lại sự xâm lăng của ma tộc và khám phá vô tận không gian."),
    ("Mục Thần Ký", "Tần Mục được nhặt bên bờ sông, được chín vị tàn lão ở Tàn Lão Thôn nuôi dưỡng. Những lão già tàn tật này thực chất là những cự phách đáng sợ nhất của thế giới. Tần Mục được họ truyền thụ vô số tuyệt học, sau đó bước vào thế giới tu chân đầy mưu mô, tìm cách lật đổ ách thống trị của thiên thần."),
    ("Đạo Quân", "Thương Tông đại lục cường giả vi tôn. Ngưu Hữu Đạo, một thiên tài lừa đảo của hiện đại, chuyển sinh thành một đệ tử đạo quan sắp sụp đổ. Hắn không có thiên phú dị bẩm, nhưng có cái đầu mưu mô xảo quyệt. Dựa vào sự tính toán, hắn từng bước thao túng các thế lực lớn, trở thành bá chủ chân chính."),
    ("Tu Chân Liêu Thiên Quần", "Tống Thư Hàng tình cờ được thêm vào một nhóm chat QQ, bên trong toàn những người tự xưng là chân quân, tiền bối tu tiên. Tưởng đó chỉ là hội những người chuuni, cho đến khi hắn nhận ra mọi thứ là thật! Câu chuyện hài hước nhưng đầy hấp dẫn về một nam sinh hiện đại bước chân vào tu chân giới."),
    ("Toàn Chức Cao Thủ", "Diệp Tu, tuyển thủ huyền thoại của tựa game Vinh Quang, bị câu lạc bộ ép giải nghệ. Hắn làm quản lý quán net và bắt đầu lại từ đầu tại server thứ 10 bằng một tài khoản mới và một vũ khí tự chế. Diệp Tu dần tập hợp đồng đội mới, quay trở lại đấu trường chuyên nghiệp và đoạt lại chức vô địch."),
    ("Kiếm Lai", "Trần Bình An, một thiếu niên bần hàn ở một thị trấn nhỏ nhoi, vô tình bị cuốn vào những âm mưu lớn của tu tiên giới. Dù xuất thân thấp kém, hắn lại có tính cách kiên định, ngay thẳng. Tay cầm mộc kiếm, hắn bước ra khỏi tiểu trấn nhỏ, dùng lý lẽ và nắm đấm của mình để đoạt lấy một khoảng trời trong thế giới tu tiên."),
    ("Tuyết Trung Hãn Đao Hành", "Từ Phượng Niên, thế tử của Bắc Lương vương, giả ngốc để tránh sự ghen ghét của triều đình. Thực chất, hắn là một người thông minh sắc sảo, giấu tài trong lớp vỏ bọc ăn chơi trác táng. Vì bảo vệ gia đình và Bắc Lương, hắn đã lột xác, cầm đao bước ra giang hồ, trở thành một cao thủ vô song."),
    ("Tru Tiên", "Trương Tiểu Phàm mồ côi cha mẹ từ nhỏ, được Thanh Vân Môn thu nhận. Tư chất kém cỏi, bị coi thường, nhưng vô tình sở hữu pháp bảo chí hung. Cuộc đời cậu rơi vào vòng xoáy bi kịch khi phát hiện ra sự thật về cái chết của gia đình và sự dối trá của cái gọi là chính đạo, cuối cùng hóa thân thành Quỷ Lệ."),
    ("Cực Phẩm Gia Đinh", "Lâm Vãn Vinh, một giám đốc bán hàng xuất sắc ở hiện đại, xuyên không về một thế giới cổ đại. Hắn bất đắc dĩ phải vào làm gia đinh cho một gia tộc kinh doanh lụa lớn. Bằng tài trí kinh doanh hiện đại và tính cách phong lưu, hắn giúp gia tộc vượt qua khó khăn, đồng thời thu thập vô số hồng nhan tri kỷ."),
    ("Dị Thế Tà Quân", "Quân Tà, đệ nhất sát thủ hiện đại, bị phản bội và xuyên không vào thân xác một thiếu gia hoàn khố phế vật của gia tộc quân nhân ở dị giới. Với tính cách tà ác, tàn nhẫn nhưng cực kỳ nghĩa khí, hắn sử dụng kiến thức sát thủ và tu luyện thần công, từng bước đánh bại kẻ thù, bảo vệ gia tộc và bá chiếm thiên hạ."),
    ("Lăng Thiên Kiếm Thần", "Diệp Lăng Thiên, một thiếu niên mang huyết mạch thần bí, bị hãm hại trở thành phế nhân. Không bỏ cuộc, hắn vô tình đạt được một thanh hắc kiếm thần bí, chứa đựng truyền thừa vô thượng. Từ đó, hắn bước lên con đường nghịch tập, trảm yêu trừ ma, dùng kiếm trong tay chẻ dọc cả thiên địa càn khôn."),
    ("Đế Bá", "Lý Thất Dạ vốn là một con quạ đen tồn tại qua hàng triệu năm, dẫn dắt các thế hệ Tiên Đế. Một ngày nọ, hắn tìm lại được thân xác thật của mình. Từ đây, hắn mang theo vô số bí mật và kiến thức từ thời viễn cổ, bá đạo hoành hành khắp chư thiên vạn giới, không ai cản nổi bước chân cường hãn của hắn."),
    ("Vũ Luyện Điên Phong", "Dương Khai, đệ tử quét rác của một môn phái nhỏ, bắt đầu quật khởi sau khi nhặt được một cuốn Hắc Thư bí ẩn. Dù khởi điểm thấp kém, hắn dùng sự kiên trì kinh người, ý chí bất khuất vượt qua mọi cực hạn, từng bước vươn ra Tinh Vực, mở ra con đường võ đạo đi tới đỉnh cao vĩnh hằng."),
    ("Võ Thần Chúa Tể", "Tần Trần, cường giả đỉnh cấp của Võ Lục, bị bạn thân và người yêu phản bội, rơi xuống Vực Sâu. Ba trăm năm sau, hắn tái sinh vào thân thể một thiếu niên bị khinh rẻ. Mang theo trí nhớ kiếp trước, Tần Trần một lần nữa quật khởi, luyện đan, tu kiếm, dọn dẹp phản đồ, bước lên ngôi vị cao nhất."),
    ("Nghịch Thiên Tà Thần", "Vân Triệt bị người đời truy sát vì sở hữu Thiên Độc Châu, phải nhảy xuống Vực Thẳm. Hắn sống lại ở kiếp khác, dung hợp sức mạnh kỳ dị. Trải qua nhiều thăng trầm, với bản tính đa tình và tàn nhẫn với kẻ thù, hắn khuấy đảo cả các Thần Tinh, cứu vãn tinh vương, để lại một truyền thuyết bất diệt."),
    ("Vạn Cổ Thần Đế", "Trương Nhược Trần, Thái tử của Thánh Minh Trung Ương Đế Quốc, bị hôn thê là Trì Dao công chúa giết hại. Tám trăm năm sau, hắn sống lại trong một thân xác ốm yếu. Lúc này Trì Dao đã trở thành Nữ Hoàng thống nhất thiên hạ. Nhược Trần bắt đầu tu luyện lại, quyết tâm tìm hiểu sự thật và lấy lại những gì đã mất."),
    ("Nguyên Tôn", "Chu Nguyên, Thái tử vương triều Đại Chu, vốn mang Thánh Long khí vận nhưng bị cướp đoạt, trở thành phế nhân không thể tu luyện. Dù vậy, hắn không chịu khuất phục số phận, được gặp gỡ một sư phụ thần bí. Chu Nguyên từng bước khôi phục khí vận, bước ra khỏi vương triều nhỏ nhoi, tiến lên đỉnh cao của Nguyên Tôn thế giới."),
    ("Yêu Thần Ký", "Nhiếp Ly, một Yêu Linh Sư cường đại, chết đi và được trọng sinh về lúc 13 tuổi. Hắn thề sẽ thay đổi thảm kịch kiếp trước, bảo vệ thành Quang Hủy và những người mình yêu thương. Bằng kiến thức tu luyện phong phú, hắn nhanh chóng mạnh lên, dẫn dắt đồng đội chống lại sự đe dọa của Yêu thú và các cường giả tà ác."),
    ("Bách Luyện Thành Thần", "La Chinh, thiếu gia một gia tộc sa sút, vô tình hóa thân thành một loại pháp bảo hình người. Nhờ chịu đựng những đòn tấn công, cơ thể hắn càng trở nên cứng rắn và mạnh mẽ hơn. Hắn bước lên con đường tu luyện kỳ dị, giải cứu muội muội, chống lại các cường giả Thần Vực và giải mã nguồn gốc thế giới."),
    ("Tuyệt Thế Đường Môn", "Mười vạn năm sau thời đại của Đấu La Đại Lục, Đường Môn đã suy tàn. Hoắc Vũ Hạo, một thiếu niên có xuất thân thấp kém, gia nhập học viện Sử Lai Khắc và kết bạn với một người bí ẩn. Với sự nỗ lực phi thường và tinh thần của Đường Môn, cậu tạo ra hệ thống hồn linh, vực dậy uy danh của Đường Môn một lần nữa."),
    ("Long Vương Truyền Thuyết", "Vạn năm trôi qua kể từ khi Đường Môn phục hưng, hồn thú trên Đấu La Đại Lục đang đối mặt với nguy cơ tuyệt chủng. Đường Vũ Lân, một thiếu niên bình thường, mang trong mình huyết mạch Kim Long Vương thần bí. Hắn bước lên con đường tu luyện đầy chông gai, trở thành người dung hòa mâu thuẫn giữa nhân loại và hồn thú."),
    ("Chung Cực Đấu La", "Mười vạn năm sau, văn minh nhân loại đã mở rộng ra ngoài vũ trụ. Một cậu bé được tìm thấy trong quả trứng băng ở vùng cực Bắc. Lam Hiên Vũ mang huyết mạch Long Thần, bắt đầu học tập tại học viện Sử Lai Khắc. Cậu cùng bạn bè tạo nên kỳ tích, khám phá vũ trụ và vươn tới cảnh giới Thần Linh cao nhất."),
    ("Đấu La Đại Lục", "Đường Tam, đệ tử ngoại môn của Đường Môn, vì đánh cắp bí kíp nội môn mà phải gieo mình xuống vách đá. Cậu tái sinh ở Đấu La Đại Lục, một thế giới chỉ có võ hồn. Bằng kiến thức ám khí kiếp trước và song sinh võ hồn hiếm có, Đường Tam từng bước mạnh lên, đối mặt với cường địch Vũ Tắc Thiên và trở thành Hải Thần."),
    ("Nhất Kiếm Độc Tôn", "Diệp Huyền mồ côi, muội muội mắc bệnh nặng, bản thân lại bị gia tộc trục xuất. Tuyệt vọng, hắn tình cờ nhận được một không gian chứa đầy kiếm ý. Từ đó, hắn bước lên con đường kiếm tu chân chính, chỉ cần một thanh kiếm, mặc kệ kẻ địch là ai, hắn đều chém tận giết tuyệt, độc tôn thiên hạ."),
    ("Cửu Tinh Bá Thể Quyết", "Long Trần vốn mang trong mình huyết mạch cường đại nhưng bị tính kế rút cạn linh căn, trở thành một phế vật. Vô tình nhận được Cửu Tinh Bá Thể Quyết, hắn thức tỉnh. Tính cách bạo liệt, hỏa bạo, không bao giờ chịu nhún nhường, Long Trần dấn thân vào con đường đồ thần diệt ma, tạo nên những chiến tích chấn động."),
    ("Thái Cổ Thần Vương", "Tần Vấn Thiên sinh ra đã bị cắt đứt kinh mạch, nhưng vô tình kết nối được với Tinh Thần xa xôi nhất trên cửu thiên. Cậu bắt đầu ngưng tụ Tinh Hồn, tu luyện Tinh Thần chi lực. Bằng sự phẫn nộ trước sự bất công và phản bội, hắn vượt lên tất cả, chiến đấu để trở thành vị Thần Vương vĩ đại nhất của Thái Cổ."),
    ("Vô Thượng Thần Đế", "Mục Vân, Tiên Vương uy danh hiển hách, vì nắm giữ Tru Thiên Đồ mà bị hãm hại. Tỉnh dậy, hắn phát hiện mình đã nhập vào một thiếu niên vô dụng. Dựa vào ký ức của một đời kiêu hùng, Mục Vân bắt đầu hành trình nghịch thiên cải mệnh, tu luyện võ kỹ bá đạo, một lần nữa khuấy đảo càn khôn vạn giới."),
    ("Thần Ấn Vương Tọa", "Long Hạo Thần vì cứu mẹ nên đã nỗ lực trở thành một Kỵ sĩ. Trong một thế giới bị Ma tộc xâm chiếm, hắn dẫn dắt đồng đội của mình chiến đấu dũng cảm, đánh bại vô số ma thần cường đại. Hắn sử dụng Thần Ấn Vương Tọa, mang lại ánh sáng và hòa bình cho nhân loại, trở thành Kỵ sĩ vĩ đại nhất mọi thời đại."),
    ("Thiên Đạo Đồ Thư Quán", "Trương Huyền xuyên không trở thành một giáo viên sắp bị đuổi việc ở một thế giới tôn sư trọng đạo. Trong não hắn xuất hiện một thư viện thần bí có thể nhìn thấu mọi nhược điểm của con người và công pháp. Từ đây, Trương Huyền bắt đầu sự nghiệp dạy học giả heo ăn thịt hổ, đào tạo ra vô số học trò thiên tài xuất chúng."),
    ("Mao Sơn Tróc Quỷ Nhân", "Diệp Thiếu Dương, truyền nhân cuối cùng của Mao Sơn, hạ sơn diệt quỷ trừ tà. Bằng đạo pháp thâm hậu và tính cách khôi hài, hắn tiêu diệt lệ quỷ, thu phục yêu tinh, khám phá ra những bí mật kinh hoàng đằng sau những âm mưu của các thế lực tà đạo và vong linh trong thế giới hiện đại.")
]

def generate_slug(title):
    import re
    from unicodedata import normalize
    title = normalize("NFD", title)
    title = title.encode("ascii", "ignore").decode("utf-8")
    title = title.lower()
    title = title.replace('đ', 'd')
    title = re.sub(r'[^a-z0-9]', '-', title)
    title = re.sub(r'-+', '-', title).strip('-')
    return title

java_code = """package com.example.du_an_web_doc_truyen_chu.config;

import com.example.du_an_web_doc_truyen_chu.entity.*;
import com.example.du_an_web_doc_truyen_chu.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final GenreRepository genreRepository;
    private final NovelRepository novelRepository;
    private final ChapterRepository chapterRepository;
    private final CommentRepository commentRepository;
    private final NotificationRepository notificationRepository;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        if (novelRepository.count() > 0) {
            log.info("Database already seeded. Skipping massive data generation.");
            return;
        }

        log.info("Starting massive data seeding for WebTruyen...");

        // 1. Check or create users (ID 1 to 5 as requested)
        List<User> users = userRepository.findAll();
        if (users.isEmpty()) {
            log.info("No users found. Creating default users 1 to 5.");
            for (int i = 1; i <= 5; i++) {
                User u = User.builder()
                        .username("user" + i)
                        .email("user" + i + "@webtruyen.com")
                        .password("$2a$10$xyz123") // dummy bcrypt
                        .fullName("Người Dùng " + i)
                        .role(i <= 2 ? User.UserRole.CREATOR : User.UserRole.READER)
                        .status(User.UserStatus.ACTIVE)
                        .build();
                userRepository.save(u);
                users.add(u);
            }
        } else if (users.size() > 5) {
            users = users.subList(0, 5); // Use first 5 users
        }

        // 2. Generate Genres
        List<Genre> genres = new ArrayList<>();
"""

for g in genres:
    java_code += f'        genres.add(Genre.builder().name("{g[0]}").slug("{g[1]}").description("{g[2]}").build());\n'

java_code += """        genres = genreRepository.saveAll(genres);
        log.info("Seeded " + genres.size() + " genres.");

        // 3. Generate Novels and Novel_Genres
        List<Novel> novels = new ArrayList<>();
        Random random = new Random(12345); // Seed for consistency
        String[][] novelData = {
"""

for i, n in enumerate(novels):
    title = n[0].replace('"', '\\"')
    slug = generate_slug(title)
    summary = n[1].replace('"', '\\"')
    comma = "," if i < len(novels) - 1 else ""
    java_code += f'            {{"{title}", "{slug}", "{summary}"}}{comma}\n'

java_code += """        };

        for (int i = 0; i < novelData.length; i++) {
            String title = novelData[i][0];
            String slug = novelData[i][1];
            String summary = novelData[i][2];
            
            // Randomly assign 2 to 3 genres
            Set<Genre> novelGenres = new HashSet<>();
            int numGenres = random.nextInt(2) + 2;
            while (novelGenres.size() < numGenres) {
                novelGenres.add(genres.get(random.nextInt(genres.size())));
            }
            
            User author = users.get(random.nextInt(users.size()));
            
            Novel novel = Novel.builder()
                    .title(title)
                    .slug(slug)
                    .summary(summary)
                    .coverUrl("https://placehold.co/400x600/1e293b/ffffff?text=" + slug.replace("-", "+"))
                    .status(random.nextBoolean() ? Novel.NovelStatus.ONGOING : Novel.NovelStatus.COMPLETED)
                    .viewCount((long) (1000 + random.nextInt(499000)))
                    .author(author)
                    .genres(new ArrayList<>(novelGenres))
                    .build();
            novels.add(novel);
        }
        
        novels = novelRepository.saveAll(novels);
        log.info("Seeded " + novels.size() + " novels.");

        // 4. Generate Chapters
        List<Chapter> chapters = new ArrayList<>();
        // Pick first 10 novels to generate 15 chapters each
        for (int i = 0; i < Math.min(10, novels.size()); i++) {
            Novel novel = novels.get(i);
            for (int c = 1; c <= 15; c++) {
                String content = "<p>Trong ánh sáng mờ ảo của thiên địa, những luồng linh khí cuồn cuộn đổ về phía đỉnh núi, nơi một thanh niên đang ngồi xếp bằng. Hắn thở ra một hơi dài, mở mắt ra, ánh chớp lóe lên như xuyên thủng cả hư không.</p>"
                        + "<p>Trải qua bao nhiêu năm tu luyện gian khổ, đây là thời khắc quan trọng nhất. Nếu vượt qua, sẽ cá chép hóa rồng, thọ cùng thiên địa. Còn nếu thất bại, sẽ hôi phi yên diệt, thần hồn tiêu tán.</p>"
                        + "<p>Đột nhiên, thiên kiếp giáng xuống. Hàng vạn đạo lôi đình chói lòa giáng thẳng xuống đỉnh đầu hắn. Hắn không hề lùi bước, ngửa mặt lên trời hét lớn, tung ra pháp bảo mạnh nhất của mình. Sự va chạm tạo ra một vụ nổ kinh hoàng chấn động phương viên vạn dặm...</p>"
                        + "<p>Cuộc hành trình vĩ đại của hắn chỉ mới bắt đầu. Những thế lực cổ xưa đang rục rịch, những âm mưu tàn khốc đang chực chờ phía trước. Nhưng với ý chí kiên định như kim cang, hắn nguyện ý dùng thanh kiếm trong tay, dẹp yên mọi chướng ngại, viết nên truyền thuyết vô tiền khoáng hậu!</p>";
                
                String[] chapterTitles = {"Khởi Đầu Nan", "Cơ Duyên Kỳ Ngộ", "Thoát Hiểm", "Tiến Vào Tông Môn", "Giao Tranh", "Đột Phá", "Tâm Ma", "Bí Cảnh", "Thu Hoạch", "Chấn Động", "Trở Về", "Tử Chiến", "Tuyệt Cảnh", "Phản Kích", "Phi Thăng"};
                String title = "Chương " + c + ": " + chapterTitles[(c-1) % chapterTitles.length];
                
                chapters.add(Chapter.builder()
                        .chapterNumber(c)
                        .title(title)
                        .content(content)
                        .status(Chapter.ChapterStatus.PUBLISHED)
                        .novel(novel)
                        .build());
            }
        }
        chapterRepository.saveAll(chapters);
        log.info("Seeded " + chapters.size() + " chapters.");

        // 5. Generate Comments
        List<Comment> comments = new ArrayList<>();
        String[] commentTemplates = {
                "Truyện bánh cuốn quá, thức trắng đêm để đọc, 10 điểm không có nhưng!",
                "Main thông minh quyết đoán, không thánh mẫu, duyệt!",
                "Tác giả ra chương đều đặn nhé, hóng mãi thôi.",
                "Đoạn này logic hơi cấn tí nhưng tổng thể vẫn hay, rất đáng xem.",
                "Siêu phẩm của năm đây rồi, mong truyện sớm ra hoạt hình.",
                "Cốt truyện cuốn hút, đọc liền tù tì 50 chương không thấy chán.",
                "Thế giới quan rộng lớn, miêu tả sinh động, quá xuất sắc.",
                "Một trong số ít những truyện mà ta có thể đọc lại lần thứ hai."
        };
        
        for (int i = 0; i < 60; i++) {
            Novel targetNovel = novels.get(random.nextInt(novels.size()));
            User user = users.get(random.nextInt(users.size()));
            String commentContent = commentTemplates[random.nextInt(commentTemplates.length)];
            
            comments.add(Comment.builder()
                    .content(commentContent)
                    .ratingStars(3 + random.nextInt(3)) // 3 to 5 stars
                    .status(Comment.CommentStatus.APPROVED)
                    .user(user)
                    .novel(targetNovel)
                    .build());
        }
        commentRepository.saveAll(comments);
        log.info("Seeded " + comments.size() + " comments.");

        // 6. Generate Notifications
        List<Notification> notifications = new ArrayList<>();
        String[] notifTemplates = {
                "Truyện '%s' vừa cập nhật chương mới, mời bạn vào đọc ngay!",
                "Bình luận của bạn tại truyện '%s' đã được quản trị viên duyệt.",
                "Có người vừa trả lời bình luận của bạn trong truyện '%s'."
        };
        
        for (int i = 0; i < 50; i++) {
            User user = users.get(random.nextInt(users.size()));
            Novel targetNovel = novels.get(random.nextInt(novels.size()));
            String message = String.format(notifTemplates[random.nextInt(notifTemplates.length)], targetNovel.getTitle());
            
            notifications.add(Notification.builder()
                    .type(Notification.NotificationType.SYSTEM_ALERT)
                    .title("Thông báo mới")
                    .message(message)
                    .isRead(random.nextBoolean())
                    .user(user)
                    .build());
        }
        notificationRepository.saveAll(notifications);
        log.info("Seeded " + notifications.size() + " notifications.");
        
        log.info("Massive data seeding completed successfully!");
    }
}
"""

with open("e:/Du_An_Web_doc_truyen_chu/src/main/java/com/example/du_an_web_doc_truyen_chu/config/DataSeeder.java", "w", encoding="utf-8") as f:
    f.write(java_code)

print("Generated and written DataSeeder.java successfully.")
