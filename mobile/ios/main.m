// CamBuzz iPhone client. Only the production origin runs in the app's web view.
#import <UIKit/UIKit.h>
#import <WebKit/WebKit.h>
#import <AuthenticationServices/AuthenticationServices.h>

static NSString *const home = @"https://sturent-beta.vercel.app/";
static NSString *const scheme = @"app.cambuzz.campus";

static BOOL secure(NSURL *url, NSString *host) {
    return [url.scheme.lowercaseString isEqual:@"https"] &&
        [url.host.lowercaseString isEqual:host] && !url.user && !url.password &&
        (!url.port || url.port.integerValue == 443);
}

@interface Campus : UIViewController <WKNavigationDelegate, WKUIDelegate,
    ASWebAuthenticationPresentationContextProviding, WKDownloadDelegate>
@property(nonatomic,strong) WKWebView *web;
@property(nonatomic,strong) ASWebAuthenticationSession *login;
@property(nonatomic,strong) NSMapTable<WKDownload *, NSURL *> *files;
@property(nonatomic,strong) UIButton *retry;
@end

@implementation Campus
- (void)viewDidLoad {
    [super viewDidLoad];
    self.view.backgroundColor = UIColor.systemBackgroundColor;
    self.files = [NSMapTable weakToStrongObjectsMapTable];
    WKWebViewConfiguration *config = [WKWebViewConfiguration new];
    config.applicationNameForUserAgent = @"CamBuzzIOS/1.0";
    self.web = [[WKWebView alloc] initWithFrame:CGRectZero configuration:config];
    self.web.navigationDelegate = self;
    self.web.UIDelegate = self;
    self.web.allowsBackForwardNavigationGestures = YES;
    self.web.translatesAutoresizingMaskIntoConstraints = NO;
    [self.view addSubview:self.web];
    self.retry = [UIButton buttonWithType:UIButtonTypeSystem];
    self.retry.translatesAutoresizingMaskIntoConstraints = NO;
    [self.retry setTitle:@"CamBuzz couldn’t connect. Tap to retry" forState:UIControlStateNormal];
    [self.retry addTarget:self action:@selector(start) forControlEvents:UIControlEventTouchUpInside];
    [self.view addSubview:self.retry];
    UILayoutGuide *safe = self.view.safeAreaLayoutGuide;
    [NSLayoutConstraint activateConstraints:@[
        [self.web.topAnchor constraintEqualToAnchor:safe.topAnchor],
        [self.web.bottomAnchor constraintEqualToAnchor:safe.bottomAnchor],
        [self.web.leadingAnchor constraintEqualToAnchor:safe.leadingAnchor],
        [self.web.trailingAnchor constraintEqualToAnchor:safe.trailingAnchor],
        [self.retry.centerXAnchor constraintEqualToAnchor:safe.centerXAnchor],
        [self.retry.centerYAnchor constraintEqualToAnchor:safe.centerYAnchor]
    ]];
    [self start];
}
- (void)start {
    self.retry.hidden = YES;
    [self.web loadRequest:[NSURLRequest requestWithURL:[NSURL URLWithString:home]]];
}
- (void)webView:(WKWebView *)view didFailProvisionalNavigation:(WKNavigation *)nav withError:(NSError *)error {
    if (error.code != NSURLErrorCancelled && error.code != 102) self.retry.hidden = NO;
}
- (void)webView:(WKWebView *)view didFailNavigation:(WKNavigation *)nav withError:(NSError *)error {
    [self webView:view didFailProvisionalNavigation:nav withError:error];
}
- (void)webView:(WKWebView *)view didFinishNavigation:(WKNavigation *)nav { self.retry.hidden = YES; }
- (void)webViewWebContentProcessDidTerminate:(WKWebView *)view { [self start]; }
- (ASPresentationAnchor)presentationAnchorForWebAuthenticationSession:(ASWebAuthenticationSession *)session {
    return self.view.window;
}
- (void)authorize:(NSURL *)url {
    if (self.login) return;
    __weak Campus *weak = self;
    self.login = [[ASWebAuthenticationSession alloc] initWithURL:url callbackURLScheme:scheme
        completionHandler:^(NSURL *callback, NSError *error) {
            dispatch_async(dispatch_get_main_queue(), ^{
                Campus *owner = weak;
                owner.login = nil;
                if (!owner || error.code == ASWebAuthenticationSessionErrorCodeCanceledLogin) return;
                if ([callback.scheme isEqual:scheme] && [callback.host isEqual:@"auth"] &&
                    [callback.path isEqual:@"/finish"]) {
                    for (NSURLQueryItem *q in [NSURLComponents componentsWithURL:callback resolvingAgainstBaseURL:NO].queryItems) {
                        if ([q.name isEqual:@"code"] && q.value.length && q.value.length < 512) {
                            NSURLComponents *target = [NSURLComponents componentsWithString:home];
                            target.queryItems = @[q];
                            [owner.web loadRequest:[NSURLRequest requestWithURL:target.URL]];
                            return;
                        }
                    }
                }
                [owner notice:@"Sign-in didn’t finish. Try again or use an email code."];
            });
        }];
    self.login.presentationContextProvider = self;
    if (![self.login start]) {
        self.login = nil;
        [self notice:@"Couldn’t open sign-in. Please use an email code."];
    }
}
- (void)webView:(WKWebView *)view decidePolicyForNavigationAction:(WKNavigationAction *)action
        decisionHandler:(void (^)(WKNavigationActionPolicy))decide {
    NSURL *url = action.request.URL;
    BOOL internal = secure(url, @"sturent-beta.vercel.app");
    if (action.shouldPerformDownload && (internal || [url.scheme isEqual:@"blob"] || [url.scheme isEqual:@"data"])) {
        decide(WKNavigationActionPolicyDownload);
        return;
    }
    if (internal && action.targetFrame.isMainFrame) { decide(WKNavigationActionPolicyAllow); return; }
    decide(WKNavigationActionPolicyCancel);
    if (secure(url, @"fflzxjtlrknrpyxndvfk.supabase.co") && [url.path isEqual:@"/auth/v1/authorize"]
        && action.sourceFrame.isMainFrame && secure(view.URL, @"sturent-beta.vercel.app")) {
        [self authorize:url];
    } else if (internal && !action.targetFrame) {
        [view loadRequest:action.request];
    } else if (action.navigationType == WKNavigationTypeLinkActivated &&
               ([@[@"https", @"mailto", @"tel"] containsObject:url.scheme])) {
        [UIApplication.sharedApplication openURL:url options:@{} completionHandler:nil];
    }
}
- (void)webView:(WKWebView *)view navigationAction:(WKNavigationAction *)action didBecomeDownload:(WKDownload *)download {
    download.delegate = self;
}
- (void)download:(WKDownload *)download decideDestinationUsingResponse:(NSURLResponse *)response
        suggestedFilename:(NSString *)name completionHandler:(void (^)(NSURL *))done {
    NSString *ext = name.pathExtension.lowercaseString;
    if (![@[@"pdf",@"json",@"csv",@"ics",@"png",@"webp",@"jpg",@"jpeg"] containsObject:ext]) ext = @"dat";
    NSURL *file = [NSURL fileURLWithPath:[NSTemporaryDirectory() stringByAppendingPathComponent:
        [NSString stringWithFormat:@"CamBuzz-%@.%@", NSUUID.UUID.UUIDString, ext]]];
    [self.files setObject:file forKey:download];
    done(file);
}
- (void)downloadDidFinish:(WKDownload *)download {
    NSURL *file = [self.files objectForKey:download];
    if (!file) return;
    UIActivityViewController *share = [[UIActivityViewController alloc] initWithActivityItems:@[file] applicationActivities:nil];
    share.popoverPresentationController.sourceView = self.view;
    share.completionWithItemsHandler = ^(UIActivityType type, BOOL sent, NSArray *items, NSError *error) {
        [NSFileManager.defaultManager removeItemAtURL:file error:NULL];
    };
    [self presentViewController:share animated:YES completion:nil];
}
- (void)download:(WKDownload *)download didFailWithError:(NSError *)error resumeData:(NSData *)data {
    NSURL *file = [self.files objectForKey:download];
    if (file) [NSFileManager.defaultManager removeItemAtURL:file error:NULL];
    [self notice:@"Download failed. Please try again."];
}
- (void)notice:(NSString *)text {
    [self prompt:text cancel:NO completion:^(BOOL ok){}];
}
- (void)prompt:(NSString *)text cancel:(BOOL)cancel completion:(void (^)(BOOL))done {
    if (self.presentedViewController) { done(NO); return; }
    UIAlertController *alert = [UIAlertController alertControllerWithTitle:@"CamBuzz" message:text preferredStyle:UIAlertControllerStyleAlert];
    if (cancel) [alert addAction:[UIAlertAction actionWithTitle:@"Cancel" style:UIAlertActionStyleCancel handler:^(UIAlertAction *a){ done(NO); }]];
    [alert addAction:[UIAlertAction actionWithTitle:@"OK" style:UIAlertActionStyleDefault handler:^(UIAlertAction *a){ done(YES); }]];
    [self presentViewController:alert animated:YES completion:nil];
}
- (void)webView:(WKWebView *)view runJavaScriptConfirmPanelWithMessage:(NSString *)text
        initiatedByFrame:(WKFrameInfo *)frame completionHandler:(void (^)(BOOL))done {
    [self prompt:text cancel:YES completion:done];
}
- (void)webView:(WKWebView *)view runJavaScriptTextInputPanelWithPrompt:(NSString *)text
        defaultText:(NSString *)value initiatedByFrame:(WKFrameInfo *)frame completionHandler:(void (^)(NSString *))done {
    if (self.presentedViewController) { done(nil); return; }
    UIAlertController *alert = [UIAlertController alertControllerWithTitle:@"CamBuzz" message:text preferredStyle:UIAlertControllerStyleAlert];
    [alert addTextFieldWithConfigurationHandler:^(UITextField *field){ field.text = value; }];
    __weak UIAlertController *weakAlert = alert;
    [alert addAction:[UIAlertAction actionWithTitle:@"Cancel" style:UIAlertActionStyleCancel handler:^(UIAlertAction *a){ done(nil); }]];
    [alert addAction:[UIAlertAction actionWithTitle:@"OK" style:UIAlertActionStyleDefault handler:^(UIAlertAction *a){ done(weakAlert.textFields.firstObject.text); }]];
    [self presentViewController:alert animated:YES completion:nil];
}
- (void)webView:(WKWebView *)view runJavaScriptAlertPanelWithMessage:(NSString *)text
        initiatedByFrame:(WKFrameInfo *)frame completionHandler:(void (^)(void))done {
    [self prompt:text cancel:NO completion:^(BOOL ok){done();}];
}
@end

@interface AppDelegate : UIResponder <UIApplicationDelegate>
@property(nonatomic,strong) UIWindow *window;
@end
@implementation AppDelegate
- (BOOL)application:(UIApplication *)application didFinishLaunchingWithOptions:(NSDictionary *)options {
    self.window = [[UIWindow alloc] initWithFrame:UIScreen.mainScreen.bounds];
    self.window.rootViewController = [Campus new];
    [self.window makeKeyAndVisible];
    return YES;
}
@end
int main(int argc, char *argv[]) {
    @autoreleasepool { return UIApplicationMain(argc, argv, nil, NSStringFromClass(AppDelegate.class)); }
}
