package com.wanzora.wanzoramusic.modules.pack.sandbox;

import com.wanzora.wanzoramusic.modules.pack.sandbox.Blob;

// how a slow call in the sandbox answers mochy
oneway interface ISandboxReply {
    void step(in Blob json);

    void done(in Blob json);

    void failed(String message);
}
