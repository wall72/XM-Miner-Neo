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

public class XMMiner{
	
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
		// 앱 홈을 먼저 준비합니다. 실패하면 프레임을 만들지 않고 끝냅니다(SPEC-20261222-client-resources-run REQ-3, REQ-4).
		try{
			XMAppHome.prepare();
		}catch(IllegalStateException e){
			System.err.println("XM-Miner: " + e.getMessage());
			if(!GraphicsEnvironment.isHeadless()){
				javax.swing.JOptionPane.showMessageDialog(null, e.getMessage(), "XM-Miner", javax.swing.JOptionPane.ERROR_MESSAGE);
			}
			System.exit(1);
		}

		// 내장 서버를 띄우고 세션을 연 뒤에만 프레임을 만듭니다. 실패하면 영문 메시지를 보이고 종료 코드 1로 끝냅니다
		// (SPEC-20261223-rest-table-vnode REQ-1, REQ-2). openFrame의 예외(숫자가 아닌 언어 인자 등)도 서버를 멈추고 같은 길로 끝냅니다.
		xmminer.xmclient.rest.XmRemote.startThen(() -> openFrame(args));
	}

	private static void openFrame(String[] args){
		try{
			//UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
			UIManager.setLookAndFeel("javax.swing.plaf.metal.MetalLookAndFeel");
			//UIManager.setLookAndFeel("com.sun.java.swing.plaf.motif.MotifLookAndFeel");
			//UIManager.setLookAndFeel("com.sun.java.swing.plaf.windows.WindowsLookAndFeel");
		}catch(Exception e){}

		Runtime rt = Runtime.getRuntime();
		long total = rt.totalMemory();
		System.out.println("Total Memory: " + String.valueOf(total));

		new XMMiner(languageOf(args));
	}

	// 인자가 없으면 영문(0), 1이면 한국어 UI입니다(SPEC-20261223-client-ui-english-dialogs REQ-1, D-1).
	// 숫자가 아닌 인자는 레거시처럼 NumberFormatException입니다(D-8).
	static int languageOf(String[] args){
		if(args.length>0){
			return Integer.parseInt(args[0]);
		}else{
			return 0;
		}
	}
}
