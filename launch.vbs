' Opens Jot in its own window, with no browser bars.
' Starts the small local server first if it isn't running, then opens Brave in app mode (Edge if Brave is missing).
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

browser = sh.ExpandEnvironmentStrings("%ProgramFiles%") & "\BraveSoftware\Brave-Browser\Application\brave.exe"
If Not fs.FileExists(browser) Then browser = sh.ExpandEnvironmentStrings("%LOCALAPPDATA%") & "\BraveSoftware\Brave-Browser\Application\brave.exe"
If Not fs.FileExists(browser) Then browser = sh.ExpandEnvironmentStrings("%ProgramFiles(x86)%") & "\Microsoft\Edge\Application\msedge.exe"
sh.Run """" & browser & """ --app=" & url & " --window-size=1280,860", 1, False
