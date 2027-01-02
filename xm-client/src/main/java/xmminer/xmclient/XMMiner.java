//Title:      XM-Miner
//Version:    
//Copyright:  Copyright (c) 1999
//Author:     Yong Uk Song
//Company:    DIS
//Description:XM-Miner

package xmminer.xmclient;

import javax.swing.UIManager;
import java.awt.*;
import java.awt.event.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMMiner{
	private static final Logger logger = LoggerFactory.getLogger(XMMiner.class);

	// 창 제목, 인쇄 제목, 프로그램 정보 창이 함께 쓰는 표시용 버전입니다.
	public static final String VERSION = "V2.0";
	public static final String TITLE = "XM-Miner " + VERSION;
	
	boolean packFrame = false;

	public XMMiner(int lan){
		XMMinerFrame frame = new XMMinerFrame(lan);

		if (packFrame) frame.pack();
		else frame.validate();
		
		Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
		Dimension frameSize = frame.getSize();
		
		if (frameSize.height > screenSize.height) frameSize.height = screenSize.height;
		if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
		frame.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);

		new XMSplash(frame, "/xmminer/xmclient/images/title.gif");
		for(int i = 0; i < 3; i++){
			try{
				Thread.sleep(1000);
			}catch(InterruptedException e){}
		}

		frame.setVisible(true);
	}

	public static void main(String[] args){
		// 첫 화면(앱 홈 실패 안내)부터 고른 언어를 쓰도록 맨 앞에서 인자를 읽습니다.
		int language = languageOf(args);
		XMText.setLanguage(language);

		// 앱 홈을 먼저 준비합니다. 실패하면 프레임을 만들지 않고 끝냅니다(SPEC-20261222-client-resources-run REQ-3, REQ-4).
		try{
			XMAppHome.prepare();
		}catch(IllegalStateException e){
			logger.error("XM-Miner: {}", e.getMessage());
			if(!GraphicsEnvironment.isHeadless()){
				javax.swing.JOptionPane.showMessageDialog(null, e.getLocalizedMessage(),"XM-Miner", javax.swing.JOptionPane.ERROR_MESSAGE);
			}
			System.exit(1);
		}

		// 내장 서버를 띄우고 세션을 연 뒤에만 프레임을 만듭니다. 실패하면 선택한 언어의 메시지를 보이고 종료 코드 1로 끝냅니다
		// (SPEC-20261223-rest-table-vnode REQ-1, REQ-2). openFrame의 예외도 서버를 멈추고 같은 길로 끝냅니다.
		xmminer.xmclient.rest.XmRemote.startThen(() -> openFrame(language));
	}

	private static void openFrame(int language){
		try{
			//UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
			UIManager.setLookAndFeel("javax.swing.plaf.metal.MetalLookAndFeel");
			//UIManager.setLookAndFeel("com.sun.java.swing.plaf.motif.MotifLookAndFeel");
			//UIManager.setLookAndFeel("com.sun.java.swing.plaf.windows.WindowsLookAndFeel");
		}catch(Exception e){}

		Runtime rt = Runtime.getRuntime();
		long total = rt.totalMemory();
		logger.info("Total Memory: {}", total);

		new XMMiner(language);
	}

	// 첫 번째 인자가 없거나 en이면 영문(0), ko이면 한글(1)입니다. 그 밖의 값은 사용법을 쓰고 영문으로
	// 실행합니다(SPEC-20261230-ui-language REQ-1, REQ-2, REQ-3, D-2).
	static int languageOf(String[] args){
		if(args.length==0 || args[0].equals("en")){
			return 0;
		}
		if(args[0].equals("ko")){
			return 1;
		}
		logger.warn("Usage: xm-client [en|ko]. Unknown language argument; running in English.");
		return 0;
	}
}
