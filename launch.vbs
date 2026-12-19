' Opens Jot in its own window, with no browser bars.
' Starts the small local server first if it isn't running, then opens Jot in the default browser's app window.
Option Explicit
Dim sh, fs, here, url, browser, i
Set sh = CreateObject("WScript.Shell")
Set fs = CreateObject("Scripting.FileSystemObject")
here = fs.GetParentFolderName(WScript.ScriptFullName)
url = "http://localhost:8040/"

Function Up()
  On Error Resume Next
  Dim x : Set x = CreateObject("MSXML2.ServerXMLHTTP")
  x.setTimeouts 500, 500, 500, 500
  x.open "GET", url, False
  x.send
  Up = (Err.Number = 0 And x.status = 200)
End Function

If Not Up() Then
  sh.CurrentDirectory = here
  sh.Run "pythonw """ & here & "\serve.pyw""", 0, False
  For i = 1 To 40
    WScript.Sleep 150
    If Up() Then Exit For
  Next
End If

' Open in the default browser's own app window (no bars). Brave, Chrome, Edge and Vivaldi can do that;
' any other default browser (Firefox, for example) just opens Jot normally.
Function DefaultBrowser()
  On Error Resume Next
  Dim prog, cmd
  prog = sh.RegRead("HKCU\Software\Microsoft\Windows\Shell\Associations\UrlAssociations\https\UserChoice\ProgId")
  cmd = sh.RegRead("HKCR\" & prog & "\shell\open\command\")
  If Left(cmd, 1) = """" Then
    DefaultBrowser = Mid(cmd, 2, InStr(2, cmd, """") - 2)
  ElseIf cmd <> "" Then
    DefaultBrowser = Split(cmd, " ")(0)
  End If
End Function

browser = DefaultBrowser()
Select Case LCase(fs.GetFileName(browser))
  Case "brave.exe", "chrome.exe", "msedge.exe", "vivaldi.exe"
    If fs.FileExists(browser) Then
      sh.Run """" & browser & """ --app=" & url & " --window-size=1280,860", 1, False
      WScript.Quit
    End If
End Select
sh.Run url, 1, False
